package com.knowact.ticket.controller;

import com.knowact.common.result.PageResult;
import com.knowact.common.result.Result;
import com.knowact.ticket.dto.AssignRequest;
import com.knowact.ticket.dto.CreateTicketRequest;
import com.knowact.ticket.dto.FollowUpRequest;
import com.knowact.ticket.dto.ResolveRequest;
import com.knowact.ticket.dto.TicketDetail;
import com.knowact.ticket.entity.Ticket;
import com.knowact.ticket.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/ticket")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;

    @PostMapping("/create")
    public Result<Ticket> create(@RequestBody CreateTicketRequest req) {
        return Result.ok(ticketService.createManual(req));
    }

    @GetMapping("/list")
    public Result<PageResult<Ticket>> list(@RequestParam(required = false) String status,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "10") int size) {
        return Result.ok(ticketService.list(status, keyword, page, size));
    }

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.ok(ticketService.stats());
    }

    @GetMapping("/{id}")
    public Result<TicketDetail> detail(@PathVariable Long id) {
        return Result.ok(ticketService.detail(id));
    }

    @PostMapping("/{id}/assign")
    public Result<Ticket> assign(@PathVariable Long id, @RequestBody AssignRequest req) {
        return Result.ok(ticketService.assign(id, req));
    }

    @PostMapping("/{id}/start")
    public Result<Ticket> start(@PathVariable Long id) {
        return Result.ok(ticketService.start(id));
    }

    @PostMapping("/{id}/resolve")
    public Result<Ticket> resolve(@PathVariable Long id, @RequestBody ResolveRequest req) {
        return Result.ok(ticketService.resolve(id, req));
    }

    @PostMapping("/{id}/follow-up")
    public Result<Ticket> followUp(@PathVariable Long id, @RequestBody FollowUpRequest req) {
        return Result.ok(ticketService.followUp(id, req));
    }
}
