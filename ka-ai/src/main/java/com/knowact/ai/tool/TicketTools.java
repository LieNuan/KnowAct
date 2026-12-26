package com.knowact.ai.tool;

import com.knowact.ai.feign.TicketClient;
import com.knowact.ai.feign.dto.CreateTicketReq;
import com.knowact.ai.feign.dto.TicketDTO;
import com.knowact.common.result.Result;
import com.knowact.common.util.JsonUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 创建人工工单工具（OpenFeign → ka-ticket）
 */
@Component
@RequiredArgsConstructor
public class TicketTools {

    private final TicketClient ticketClient;
    private final ToolSupport toolSupport;

    @Tool(name = "create_ticket", description = "创建人工客服工单。当用户明确要求转人工、找人工客服、投诉，或问题仍无法解决时调用。成功后会返回工单号。")
    public String createTicket(@ToolParam(description = "工单主题，简明概括用户问题") String subject,
                               @ToolParam(description = "问题详细描述，包含用户诉求") String description,
                               @ToolParam(description = "优先级：LOW、MEDIUM 或 HIGH，可选，默认 MEDIUM", required = false) String priority,
                               ToolContext ctx) {
        Map<String, Object> args = new LinkedHashMap<>();
        args.put("subject", subject);
        args.put("description", description);
        args.put("priority", priority);
        return toolSupport.invoke("create_ticket", ctx, args, () -> {
            CreateTicketReq req = new CreateTicketReq();
            req.setTenantId(toolSupport.tenantId(ctx));
            req.setUserId(toolSupport.userId(ctx));
            req.setUsername(toolSupport.username(ctx));
            req.setSessionId(toolSupport.sessionId(ctx));
            req.setSource("AGENT_TOOL");
            req.setSubject(subject == null || subject.isBlank() ? "用户请求人工客服" : subject.trim());
            req.setDescription(description == null ? "" : description.trim());
            req.setPriority(priority == null || priority.isBlank() ? "MEDIUM" : priority.trim().toUpperCase());
            Result<TicketDTO> res = ticketClient.createTicket(req);
            TicketDTO ticket = res == null ? null : res.getData();
            if (ticket == null) {
                throw new IllegalStateException("工单服务未返回工单信息");
            }
            toolSupport.state(ctx).setCreatedTicket(ticket);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("ticketNo", ticket.getTicketNo());
            m.put("status", ticket.getStatus());
            m.put("subject", ticket.getSubject());
            m.put("priority", ticket.getPriority());
            return JsonUtil.toJson(m);
        });
    }
}
