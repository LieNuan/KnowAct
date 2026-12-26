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

@FeignClient(name = "ka-knowledge")
public interface KnowledgeClient {

    @PostMapping("/internal/eval/build-index")
    Result<Map<String, Object>> buildIndex(@RequestBody BuildIndexReq req);

    @PostMapping("/internal/eval/search")
    Result<List<RetrievedChunk>> evalSearch(@RequestBody EvalSearchReq req);

    @GetMapping("/internal/embedding-models")
    Result<List<ModelInfoDTO>> embeddingModels();

    @PostMapping("/internal/kb/qa-doc")
    Result<Map<String, Object>> createQaDoc(@RequestBody QaDocReq req);
}
