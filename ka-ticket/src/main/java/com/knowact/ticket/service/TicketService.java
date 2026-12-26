package com.knowact.ticket.service;

import com.knowact.common.context.AuthUser;
import com.knowact.common.context.UserContext;
import com.knowact.common.exception.BizException;
import com.knowact.common.result.PageResult;
import com.knowact.ticket.dto.AssignRequest;
import com.knowact.ticket.dto.CreateTicketRequest;
import com.knowact.ticket.dto.FollowUpRequest;
import com.knowact.ticket.dto.ResolveRequest;
import com.knowact.ticket.dto.TicketDetail;
import com.knowact.ticket.entity.Ticket;
import com.knowact.ticket.entity.TicketLog;
import com.knowact.ticket.mapper.TicketLogMapper;
import com.knowact.ticket.mapper.TicketMapper;
import com.knowact.ticket.statemachine.TicketAction;
import com.knowact.ticket.statemachine.TicketStateMachine;
import com.knowact.ticket.statemachine.TicketStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class TicketService {

    private static final Set<String> PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH");

    private final TicketMapper ticketMapper;
    private final TicketLogMapper ticketLogMapper;

    /** 供 AI 工具/其他服务调用（显式传入租户与用户） */
    @Transactional
    public Ticket createInternal(CreateTicketRequest req) {
        if (req.getTenantId() == null || req.getUserId() == null) {
            throw new BizException("tenantId 与 userId 不能为空");
        }
        String username = req.getUsername() != null && !req.getUsername().isBlank()
                ? req.getUsername() : "用户" + req.getUserId();
        return doCreate(req, req.getTenantId(), req.getUserId(), username,
                req.getSource() != null && !req.getSource().isBlank() ? req.getSource() : "AGENT_TOOL", 0L, "系统");
    }

    /** 当前登录用户手动创建工单 */
    @Transactional
    public Ticket createManual(CreateTicketRequest req) {
        AuthUser user = UserContext.require();
        return doCreate(req, user.getTenantId(), user.getUserId(), user.getUsername(),
                "USER_MANUAL", user.getUserId(), user.getUsername());
    }

    private Ticket doCreate(CreateTicketRequest req, Long tenantId, Long userId, String username,
                            String source, Long operatorId, String operatorName) {
        if (req.getSubject() == null || req.getSubject().isBlank()) {
            throw new BizException("工单主题不能为空");
        }
        String priority = req.getPriority() == null ? "MEDIUM" : req.getPriority().trim().toUpperCase();
        if (!PRIORITIES.contains(priority)) {
            priority = "MEDIUM";
        }
        Ticket ticket = new Ticket();
        ticket.setTicketNo("TK" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + String.format("%03d", ThreadLocalRandom.current().nextInt(1000)));
        ticket.setTenantId(tenantId);
        ticket.setUserId(userId);
        ticket.setUsername(username);
        ticket.setSessionId(req.getSessionId());
        ticket.setMessageId(req.getMessageId());
        ticket.setSource(source);
        ticket.setSubject(req.getSubject().trim());
        ticket.setDescription(req.getDescription());
        ticket.setPriority(priority);
        ticket.setStatus(TicketStatus.CREATED.name());
        ticketMapper.insert(ticket);
        addLog(ticket.getId(), TicketAction.CREATE, null, TicketStatus.CREATED.name(), operatorId, operatorName,
                "来源：" + source);
        return ticketMapper.findById(ticket.getId(), tenantId);
    }

    @Transactional
    public Ticket assign(Long id, AssignRequest req) {
        AuthUser op = requireAgent();
        if (req.getAssigneeId() == null) {
            throw new BizException("请选择处理人");
        }
        Ticket ticket = requireTicket(id, op.getTenantId());
        TicketStatus next = TicketStateMachine.next(TicketStatus.valueOf(ticket.getStatus()), TicketAction.ASSIGN, null);
        String assigneeName = req.getAssigneeName() != null && !req.getAssigneeName().isBlank()
                ? req.getAssigneeName() : "客服" + req.getAssigneeId();
        int rows = ticketMapper.assign(id, op.getTenantId(), req.getAssigneeId(), assigneeName);
        assertUpdated(rows, ticket);
        addLog(id, TicketAction.ASSIGN, ticket.getStatus(), next.name(), op.getUserId(), op.getUsername(),
                "分配给 " + assigneeName);
        return ticketMapper.findById(id, op.getTenantId());
    }

    @Transactional
    public Ticket start(Long id) {
        AuthUser op = requireAgent();
        Ticket ticket = requireTicket(id, op.getTenantId());
        TicketStatus next = TicketStateMachine.next(TicketStatus.valueOf(ticket.getStatus()), TicketAction.START, null);
        int rows = ticketMapper.start(id, op.getTenantId());
        assertUpdated(rows, ticket);
        addLog(id, TicketAction.START, ticket.getStatus(), next.name(), op.getUserId(), op.getUsername(), "开始处理");
        return ticketMapper.findById(id, op.getTenantId());
    }

    @Transactional
    public Ticket resolve(Long id, ResolveRequest req) {
        AuthUser op = requireAgent();
        if (req.getResolution() == null || req.getResolution().isBlank()) {
            throw new BizException("请填写处理结果");
        }
        Ticket ticket = requireTicket(id, op.getTenantId());
        TicketStatus next = TicketStateMachine.next(TicketStatus.valueOf(ticket.getStatus()), TicketAction.RESOLVE, null);
        int rows = ticketMapper.resolve(id, op.getTenantId(), req.getResolution().trim());
        assertUpdated(rows, ticket);
        addLog(id, TicketAction.RESOLVE, ticket.getStatus(), next.name(), op.getUserId(), op.getUsername(),
                req.getResolution().trim());
        return ticketMapper.findById(id, op.getTenantId());
    }

    @Transactional
    public Ticket followUp(Long id, FollowUpRequest req) {
        AuthUser op = requireAgent();
        Ticket ticket = requireTicket(id, op.getTenantId());
        TicketStatus next = TicketStateMachine.next(TicketStatus.valueOf(ticket.getStatus()), TicketAction.FOLLOW_UP, req.getSatisfied());
        String remark = req.getRemark() == null ? "" : req.getRemark().trim();
        int rows = Boolean.TRUE.equals(req.getSatisfied())
                ? ticketMapper.closeByFollowUp(id, op.getTenantId(), remark)
                : ticketMapper.reopenByFollowUp(id, op.getTenantId(), remark);
        assertUpdated(rows, ticket);
        String actionText = Boolean.TRUE.equals(req.getSatisfied()) ? "回访满意，工单关闭" : "回访不满意，重新处理";
        addLog(id, TicketAction.FOLLOW_UP, ticket.getStatus(), next.name(), op.getUserId(), op.getUsername(),
                actionText + (remark.isEmpty() ? "" : "：" + remark));
        return ticketMapper.findById(id, op.getTenantId());
    }

    public PageResult<Ticket> list(String status, String keyword, int page, int size) {
        AuthUser user = UserContext.require();
        Long filterUserId = "USER".equalsIgnoreCase(user.getRole()) ? user.getUserId() : null;
        int offset = Math.max(0, (page - 1) * size);
        List<Ticket> rows = ticketMapper.list(user.getTenantId(), status, keyword, filterUserId, offset, size);
        long total = ticketMapper.count(user.getTenantId(), status, keyword, filterUserId);
        return PageResult.of(total, rows);
    }

    public TicketDetail detail(Long id) {
        AuthUser user = UserContext.require();
        Ticket ticket = requireTicket(id, user.getTenantId());
        if ("USER".equalsIgnoreCase(user.getRole()) && !ticket.getUserId().equals(user.getUserId())) {
            throw new BizException(403, "无权查看该工单");
        }
        return new TicketDetail(ticket, ticketLogMapper.listByTicketId(id));
    }

    public Map<String, Object> stats() {
        Long tenantId = UserContext.tenantId();
        Map<String, Object> result = new LinkedHashMap<>();
        for (TicketStatus s : TicketStatus.values()) {
            result.put(s.name(), 0L);
        }
        long total = 0;
        for (Map<String, Object> row : ticketMapper.countByStatus(tenantId)) {
            long cnt = ((Number) row.get("cnt")).longValue();
            result.put(String.valueOf(row.get("status")), cnt);
            total += cnt;
        }
        result.put("total", total);
        return result;
    }

    private Ticket requireTicket(Long id, Long tenantId) {
        Ticket ticket = ticketMapper.findById(id, tenantId);
        if (ticket == null) {
            throw new BizException(404, "工单不存在");
        }
        return ticket;
    }

    private AuthUser requireAgent() {
        AuthUser user = UserContext.require();
        if ("USER".equalsIgnoreCase(user.getRole())) {
            throw new BizException(403, "仅管理员或客服可操作工单");
        }
        return user;
    }

    private void assertUpdated(int rows, Ticket ticket) {
        if (rows != 1) {
            throw new BizException("工单状态已变更，请刷新后重试（当前状态：" + TicketStatus.labelOf(ticket.getStatus()) + "）");
        }
    }

    private void addLog(Long ticketId, TicketAction action, String from, String to, Long operatorId, String operatorName, String remark) {
        TicketLog log = new TicketLog();
        log.setTicketId(ticketId);
        log.setAction(action.name());
        log.setFromStatus(from);
        log.setToStatus(to);
        log.setOperatorId(operatorId);
        log.setOperatorName(operatorName);
        log.setRemark(remark);
        ticketLogMapper.insert(log);
    }
}
