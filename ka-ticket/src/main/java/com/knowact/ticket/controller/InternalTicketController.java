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
 * 内部接口：供 ka-ai 的 Function Calling 工具与低置信兜底创建工单（网关不暴露 /internal/**）
 */
@RestController
@RequiredArgsConstructor
public class InternalTicketController {

    private final TicketService ticketService;

    @PostMapping("/internal/ticket/create")
    public Result<Ticket> create(@RequestBody CreateTicketRequest req) {
        return Result.ok(ticketService.createInternal(req));
    }
}
