package com.knowact.ticket.controller;

import com.knowact.common.result.Result;
import com.knowact.ticket.dto.CreateTicketRequest;
import com.knowact.ticket.entity.Ticket;
import com.knowact.ticket.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 内部接口：供 ka-ai 的 Function Calling 工具与低置信兜底创建工单（网关不暴露 /internal/**）。
 * 与对外接口的区别：租户 ID、用户 ID 不是从请求头取，而是由调用方在请求体里显式传入，
 * 因为这是服务间调用，没有经过网关的 JWT 鉴权和请求头透传。
 */
@RestController
@RequiredArgsConstructor
public class InternalTicketController {

    private final TicketService ticketService;

    /**
     * 内部建单接口（ka-ai 通过 OpenFeign 调用）
     * 请求体：{"tenantId":1,"userId":3,"username":"user1","source":"AGENT_TOOL",
     *          "sessionId":2,"messageId":null,"subject":"主题","description":"描述","priority":"MEDIUM"}
     * source 不传默认 AGENT_TOOL（模型调工具建单），AI 低置信自动兜底会传 AI_FALLBACK。
     */
    @PostMapping("/internal/ticket/create")
    public Result<Ticket> create(@RequestBody CreateTicketRequest req) {
        return Result.ok(ticketService.createInternal(req));
    }
}
