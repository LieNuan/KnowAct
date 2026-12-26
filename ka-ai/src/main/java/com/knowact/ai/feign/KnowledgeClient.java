package com.knowact.ai.feign;

import com.knowact.ai.feign.dto.RetrieveReq;
import com.knowact.ai.feign.dto.RetrievedChunk;
import com.knowact.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

@FeignClient(name = "ka-knowledge")
public interface KnowledgeClient {

    @PostMapping("/internal/retrieve")
    Result<List<RetrievedChunk>> retrieve(@RequestBody RetrieveReq req);
}
