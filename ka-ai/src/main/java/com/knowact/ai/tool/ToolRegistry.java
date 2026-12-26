package com.knowact.ai.tool;

import com.knowact.ai.entity.AiTool;
import com.knowact.ai.mapper.AiToolMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 工具白名单注册中心：仅向模型暴露 t_ai_tool 中 enabled=1 且 whitelisted=1 的工具
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ToolRegistry {

    private final AiToolMapper toolMapper;
    private final OrderTools orderTools;
    private final CourseTools courseTools;
    private final TicketTools ticketTools;
    private final KnowledgeTools knowledgeTools;

    public List<ToolCallback> whitelistedCallbacks() {
        List<AiTool> tools = toolMapper.listWhitelisted();
        Set<String> allowed = tools.stream().map(AiTool::getToolKey).collect(Collectors.toSet());
        if (allowed.isEmpty()) {
            return List.of();
        }
        ToolCallback[] all = ToolCallbacks.from(orderTools, courseTools, ticketTools, knowledgeTools);
        List<ToolCallback> result = new ArrayList<>();
        for (ToolCallback cb : all) {
            String name = cb.getToolDefinition().name();
            if (allowed.contains(name)) {
                result.add(cb);
            }
        }
        return result;
    }
}
