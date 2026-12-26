package com.knowact.ai.tool;

import com.knowact.ai.feign.KnowledgeClient;
import com.knowact.ai.feign.dto.RetrieveReq;
import com.knowact.ai.feign.dto.RetrievedChunk;
import com.knowact.common.result.Result;
import com.knowact.common.util.JsonUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 查知识库工具（OpenFeign → ka-knowledge 混合检索）
 */
@Component
@RequiredArgsConstructor
public class KnowledgeTools {

    private final KnowledgeClient knowledgeClient;
    private final ToolSupport toolSupport;

    @Tool(name = "search_knowledge", description = "在已选知识库中执行向量+关键词混合检索，返回最相关的原文片段。当需要补充知识依据或用户追问细节时调用。")
    public String searchKnowledge(@ToolParam(description = "检索问题或关键词") String query, ToolContext ctx) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("query", query);
        return toolSupport.invoke("search_knowledge", ctx, args, () -> {
            RetrieveReq req = new RetrieveReq();
            req.setTenantId(toolSupport.tenantId(ctx));
            req.setKbIds(toolSupport.kbIds(ctx));
            req.setQuery(query);
            req.setTopK(3);
            req.setMode("hybrid");
            req.setVectorWeight(0.6);
            req.setMinScore(0.12);
            Result<List<RetrievedChunk>> res = knowledgeClient.retrieve(req);
            List<RetrievedChunk> list = res == null || res.getData() == null ? List.of() : res.getData();
            if (list.isEmpty()) {
                return "知识库中未检索到与「" + query + "」相关的片段。";
            }
            List<Map<String, Object>> out = new ArrayList<>();
            for (RetrievedChunk c : list) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("docName", c.getDocName());
                m.put("score", c.getScore());
                String content = c.getContent();
                m.put("content", content != null && content.length() > 400 ? content.substring(0, 400) + "…" : content);
                out.add(m);
            }
            return JsonUtil.toJson(out);
        });
    }
}
