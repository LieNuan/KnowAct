package com.knowact.knowledge.controller;

import com.knowact.common.result.Result;
import com.knowact.knowledge.dto.BuildIndexRequest;
import com.knowact.knowledge.dto.EvalSearchRequest;
import com.knowact.knowledge.dto.QaDocRequest;
import com.knowact.knowledge.dto.RetrieveRequest;
import com.knowact.knowledge.embedding.EmbeddingService;
import com.knowact.knowledge.retrieval.RetrievedChunk;
import com.knowact.knowledge.service.EvalIndexService;
import com.knowact.knowledge.service.KnowledgeRetrievalService;
import com.knowact.knowledge.service.KnowledgeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 内部接口：供 ka-ai / ka-eval 通过 OpenFeign 调用（网关不暴露 /internal/**）。
 * 因为不经过网关，没有登录上下文，所以租户 ID 都由调用方在请求体里显式传入。
 */
@RestController
@RequiredArgsConstructor
public class InternalKnowledgeController {

    private final KnowledgeRetrievalService retrievalService;
    private final EvalIndexService evalIndexService;
    private final KnowledgeService knowledgeService;

    /**
     * 运行时混合检索（ka-ai 的问答流程和 search_knowledge 工具调用）
     * 请求体：{"tenantId":1,"kbIds":[1],"query":"问题","topK":5,"mode":"hybrid","vectorWeight":0.6,"minScore":0}
     * kbIds 为空表示检索租户下全部知识库；后四个参数都有默认值。
     */
    @PostMapping("/internal/retrieve")
    public Result<List<RetrievedChunk>> retrieve(@RequestBody RetrieveRequest req) {
        int topK = req.getTopK() == null ? 5 : req.getTopK();
        String mode = req.getMode() == null ? "hybrid" : req.getMode();
        double vw = req.getVectorWeight() == null ? 0.6 : req.getVectorWeight();
        double minScore = req.getMinScore() == null ? 0 : req.getMinScore();
        return Result.ok(retrievalService.retrieve(req.getTenantId(), req.getKbIds(), req.getQuery(), topK, mode, vw, minScore));
    }

    /**
     * 评测第一步：按指定策略和模型在内存里临时重建索引（不改动数据库里的正式切片）
     * 返回 {"indexKey":"...","chunkCount":28,"dim":512,...}，后续逐题检索用 indexKey 引用这个索引。
     */
    @PostMapping("/internal/eval/build-index")
    public Result<Map<String, Object>> buildIndex(@RequestBody BuildIndexRequest req) {
        return Result.ok(evalIndexService.build(req.getKbId(), req.getTenantId(), req.getEmbeddingModel(),
                req.getChunkStrategy(), req.getChunkSize(), req.getChunkOverlap()));
    }

    /**
     * 评测第二步：在已建好的内存索引上检索单条问题
     * 请求体：{"indexKey":"...","query":"问题","topK":5,"mode":"hybrid","vectorWeight":0.6}
     */
    @PostMapping("/internal/eval/search")
    public Result<List<RetrievedChunk>> evalSearch(@RequestBody EvalSearchRequest req) {
        return Result.ok(evalIndexService.search(req.getIndexKey(), req.getQuery(), req.getTopK(), req.getMode(), req.getVectorWeight()));
    }

    /** 评测页面下拉框用：查询可用的 Embedding 模型 */
    @GetMapping("/internal/embedding-models")
    public Result<List<EmbeddingService.ModelInfo>> embeddingModels() {
        return Result.ok(knowledgeService.embeddingModels());
    }

    /**
     * 反馈闭环入库（ka-eval 审核通过待补充问答后调用）：
     * 生成一篇 fileType=qa 的文档，按 qa 策略切片并同步完成向量化，返回 docId 等信息。
     */
    @PostMapping("/internal/kb/qa-doc")
    public Result<Map<String, Object>> createQaDoc(@RequestBody QaDocRequest req) {
        return Result.ok(knowledgeService.createQaDoc(req));
    }
}
