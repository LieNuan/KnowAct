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

/**
 * 工单对外接口（统一前缀 /api/ticket，经过网关，需要登录）。
 * 普通用户（USER）只能创建、查看自己的工单；分配/开始处理/处理完成/回访只有 ADMIN / AGENT 能操作，
 * 权限判断在 TicketService 里统一完成。
 */
@RestController
@RequestMapping("/api/ticket")
@RequiredArgsConstructor // 为 final 字段生成构造方法，由 Spring 注入 TicketService
public class TicketController {

    private final TicketService ticketService;

    /**
     * 当前登录用户手动创建工单（来源记为 USER_MANUAL）
     * 请求体：{"subject":"主题","description":"描述","priority":"MEDIUM"}
     */
    @PostMapping("/create")
    public Result<Ticket> create(@RequestBody CreateTicketRequest req) {
        return Result.ok(ticketService.createManual(req));
    }

    /**
     * 分页查询工单列表
     * status / keyword 可选；page 默认 1，size 默认 10。
     * 普通用户只能看到自己的工单，ADMIN / AGENT 能看到本租户全部工单（在 Service 里按角色处理）。
     */
    @GetMapping("/list")
    public Result<PageResult<Ticket>> list(@RequestParam(required = false) String status,
                                           @RequestParam(required = false) String keyword,
                                           @RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "10") int size) {
        return Result.ok(ticketService.list(status, keyword, page, size));
    }

    /**
     * 当前租户各状态工单数量统计
     * 返回：{"CREATED":2,"ASSIGNED":0,"PROCESSING":0,"RESOLVED":0,"CLOSED":1,"total":3}
     */
    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return Result.ok(ticketService.stats());
    }

    /**
     * 工单详情：工单本身 + 按时间正序的流转日志（前端以时间线展示）
     * 普通用户只能查看自己的工单，否则返回 403。
     */
    @GetMapping("/{id}")
    public Result<TicketDetail> detail(@PathVariable Long id) {
        return Result.ok(ticketService.detail(id));
    }

    /**
     * 分配工单：CREATED → ASSIGNED（仅 ADMIN / AGENT）
     * 请求体：{"assigneeId":2,"assigneeName":"客服小艾"}
     */
    @PostMapping("/{id}/assign")
    public Result<Ticket> assign(@PathVariable Long id, @RequestBody AssignRequest req) {
        return Result.ok(ticketService.assign(id, req));
    }

    /**
     * 开始处理：ASSIGNED → PROCESSING（仅 ADMIN / AGENT）
     */
    @PostMapping("/{id}/start")
    public Result<Ticket> start(@PathVariable Long id) {
        return Result.ok(ticketService.start(id));
    }

    /**
     * 处理完成：PROCESSING → RESOLVED（仅 ADMIN / AGENT）
     * 请求体：{"resolution":"处理结果说明"}，必填
     */
    @PostMapping("/{id}/resolve")
    public Result<Ticket> resolve(@PathVariable Long id, @RequestBody ResolveRequest req) {
        return Result.ok(ticketService.resolve(id, req));
    }

    /**
     * 回访：RESOLVED → CLOSED（满意）或 RESOLVED → PROCESSING（不满意，退回重处理）
     * 请求体：{"satisfied":true,"remark":"回访备注"}
     */
    @PostMapping("/{id}/follow-up")
    public Result<Ticket> followUp(@PathVariable Long id, @RequestBody FollowUpRequest req) {
        return Result.ok(ticketService.followUp(id, req));
    }
}
