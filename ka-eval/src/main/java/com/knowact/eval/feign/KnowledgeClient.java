package com.knowact.eval.feign;

import com.knowact.common.result.Result;
import com.knowact.eval.feign.dto.BuildIndexReq;
import com.knowact.eval.feign.dto.EvalSearchReq;
import com.knowact.eval.feign.dto.ModelInfoDTO;
import com.knowact.eval.feign.dto.QaDocReq;
import com.knowact.eval.feign.dto.RetrievedChunk;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;
import java.util.Map;

/**
 * 调用 ka-knowledge 服务的 Feign 客户端（内部接口，不走网关）。
 * 用于：构建评测临时索引、执行评测检索、查询可用 Embedding 模型、把问答写入知识库。
 */
@FeignClient(name = "ka-knowledge")
public interface KnowledgeClient {

    /** 按指定模型/分块参数在内存中重建知识库索引，返回 indexKey、chunkCount、dim 等 */
    @PostMapping("/internal/eval/build-index")
    Result<Map<String, Object>> buildIndex(@RequestBody BuildIndexReq req);

    /** 在评测索引上执行一次检索，返回 topK 条带分数的切片 */
    @PostMapping("/internal/eval/search")
    Result<List<RetrievedChunk>> evalSearch(@RequestBody EvalSearchReq req);

    /** 查询 ka-knowledge 当前可用的 Embedding 模型列表 */
    @GetMapping("/internal/embedding-models")
    Result<List<ModelInfoDTO>> embeddingModels();

    /** 把一条问答生成 QA 文档并向量化写入指定知识库，返回新建文档信息 */
    @PostMapping("/internal/kb/qa-doc")
    Result<Map<String, Object>> createQaDoc(@RequestBody QaDocReq req);
}
