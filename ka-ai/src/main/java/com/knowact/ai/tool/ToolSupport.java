package com.knowact.ai.tool;

import com.knowact.ai.dto.ToolInvocation;
import com.knowact.ai.entity.AiToolLog;
import com.knowact.ai.mapper.AiToolLogMapper;
import com.knowact.common.util.JsonUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 工具公共支撑：从 ToolContext 读取租户/会话上下文、记录调用日志、收集调用明细
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ToolSupport {

    private final AiToolLogMapper toolLogMapper;

    public ToolCallState state(ToolContext ctx) {
        Object s = ctx == null ? null : ctx.getContext().get("state");
        return s instanceof ToolCallState st ? st : new ToolCallState();
    }

    public Long tenantId(ToolContext ctx) {
        return asLong(ctx == null ? null : ctx.getContext().get("tenantId"));
    }

    public Long userId(ToolContext ctx) {
        return asLong(ctx == null ? null : ctx.getContext().get("userId"));
    }

    public Long sessionId(ToolContext ctx) {
        return asLong(ctx == null ? null : ctx.getContext().get("sessionId"));
    }

    public String username(ToolContext ctx) {
        Object v = ctx == null ? null : ctx.getContext().get("username");
        return v == null ? "用户" : String.valueOf(v);
    }

    public List<Long> kbIds(ToolContext ctx) {
        Object v = ctx == null ? null : ctx.getContext().get("kbIds");
        if (v instanceof List<?> list) {
            return list.stream().filter(Number.class::isInstance).map(o -> ((Number) o).longValue()).toList();
        }
        return List.of();
    }

    public String invoke(String toolKey, ToolContext ctx, Map<String, Object> args, Supplier<String> action) {
        long start = System.currentTimeMillis();
        boolean success = true;
        String result;
        try {
            result = action.get();
        } catch (Exception e) {
            success = false;
            result = "工具执行失败：" + e.getMessage();
            log.warn("工具执行失败 toolKey={}", toolKey, e);
        }
        int duration = (int) (System.currentTimeMillis() - start);
        if (result == null) {
            result = "";
        }
        try {
            AiToolLog row = new AiToolLog();
            row.setTenantId(tenantId(ctx));
            row.setSessionId(sessionId(ctx));
            row.setToolKey(toolKey);
            String argJson = JsonUtil.toJson(args == null ? Map.of() : args);
            row.setArguments(argJson.length() > 950 ? argJson.substring(0, 950) : argJson);
            row.setResult(result.length() > 4000 ? result.substring(0, 4000) : result);
            row.setSuccess(success ? 1 : 0);
            row.setDurationMs(duration);
            toolLogMapper.insert(row);
        } catch (Exception e) {
            log.warn("工具调用日志写入失败：{}", e.getMessage());
        }
        state(ctx).getInvocations().add(new ToolInvocation(
                toolKey,
                truncate(JsonUtil.toJson(args == null ? Map.of() : args), 500),
                truncate(result, 800),
                success,
                duration));
        return result;
    }

    private static Long asLong(Object v) {
        return v instanceof Number n ? n.longValue() : null;
    }

    private static String truncate(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
