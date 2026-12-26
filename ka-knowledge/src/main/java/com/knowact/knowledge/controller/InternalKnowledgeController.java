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
 * 内部接口：供 ka-ai / ka-eval 通过 OpenFeign 调用（网关不暴露 /internal/**）
 */
@RestController
@RequiredArgsConstructor
public class InternalKnowledgeController {

    private final KnowledgeRetrievalService retrievalService;
    private final EvalIndexService evalIndexService;
    private final KnowledgeService knowledgeService;

    @PostMapping("/internal/retrieve")
    public Result<List<RetrievedChunk>> retrieve(@RequestBody RetrieveRequest req) {
        int topK = req.getTopK() == null ? 5 : req.getTopK();
        String mode = req.getMode() == null ? "hybrid" : req.getMode();
        double vw = req.getVectorWeight() == null ? 0.6 : req.getVectorWeight();
        double minScore = req.getMinScore() == null ? 0 : req.getMinScore();
        return Result.ok(retrievalService.retrieve(req.getTenantId(), req.getKbIds(), req.getQuery(), topK, mode, vw, minScore));
    }

    @PostMapping("/internal/eval/build-index")
    public Result<Map<String, Object>> buildIndex(@RequestBody BuildIndexRequest req) {
        return Result.ok(evalIndexService.build(req.getKbId(), req.getTenantId(), req.getEmbeddingModel(),
                req.getChunkStrategy(), req.getChunkSize(), req.getChunkOverlap()));
    }

    @PostMapping("/internal/eval/search")
    public Result<List<RetrievedChunk>> evalSearch(@RequestBody EvalSearchRequest req) {
        return Result.ok(evalIndexService.search(req.getIndexKey(), req.getQuery(), req.getTopK(), req.getMode(), req.getVectorWeight()));
    }

    @GetMapping("/internal/embedding-models")
    public Result<List<EmbeddingService.ModelInfo>> embeddingModels() {
        return Result.ok(knowledgeService.embeddingModels());
    }

    @PostMapping("/internal/kb/qa-doc")
    public Result<Map<String, Object>> createQaDoc(@RequestBody QaDocRequest req) {
        return Result.ok(knowledgeService.createQaDoc(req));
    }
}
