package com.knowact.ai.feign;

import com.knowact.ai.feign.dto.RetrieveReq;
import com.knowact.ai.feign.dto.RetrievedChunk;
import com.knowact.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

/**
 * ka-knowledge 微服务的 OpenFeign 客户端
 * 走 ka-knowledge 的内部检索接口（/internal/retrieve），
 * 用于问答前的 RAG 混合检索以及工具 search_knowledge 的二次检索
 */
@FeignClient(name = "ka-knowledge")
public interface KnowledgeClient {

    /** 混合检索（向量 + 关键词），返回按得分排序的原文切片 */
    @PostMapping("/internal/retrieve")
    Result<List<RetrievedChunk>> retrieve(@RequestBody RetrieveReq req);
}
