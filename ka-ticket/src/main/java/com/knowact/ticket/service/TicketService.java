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

/**
 * 工单核心业务类：创建、分配、开始处理、处理完成、回访、列表、详情、统计。
 *
 * 每个状态变更方法都遵循同一个套路：
 * 1. requireAgent() 校验操作人必须是 ADMIN / AGENT；
 * 2. requireTicket() 按 id + 租户查工单，不存在抛 404；
 * 3. TicketStateMachine.next() 让状态机判断当前状态能否执行该动作，并算出目标状态；
 * 4. Mapper 乐观更新（where 带原状态），返回影响行数；
 * 5. assertUpdated() 检查影响行数是否为 1，不是则说明并发冲突；
 * 6. addLog() 写一条流转日志；
 * 7. 返回更新后的工单。
 * 整个方法加了 @Transactional，工单更新和日志插入在同一个事务里。
 */
@Service
@RequiredArgsConstructor // 为两个 final Mapper 生成构造方法，由 Spring 注入
public class TicketService {

    /** 合法的优先级取值，其他值统一回退为 MEDIUM */
    private static final Set<String> PRIORITIES = Set.of("LOW", "MEDIUM", "HIGH");

    private final TicketMapper ticketMapper;
    private final TicketLogMapper ticketLogMapper;

    /**
     * 供 AI 工具/其他服务调用（显式传入租户与用户）。
     * 来源 source 不传时默认 AGENT_TOOL（模型调 create_ticket 工具），
     * 操作人记为 0 / “系统”。
     */
    @Transactional
    public Ticket createInternal(CreateTicketRequest req) {
        if (req.getTenantId() == null || req.getUserId() == null) {
            throw new BizException("tenantId 与 userId 不能为空");
        }
        // 没传用户名就拼一个默认值：用户 + ID
        String username = req.getUsername() != null && !req.getUsername().isBlank()
                ? req.getUsername() : "用户" + req.getUserId();
        return doCreate(req, req.getTenantId(), req.getUserId(), username,
                req.getSource() != null && !req.getSource().isBlank() ? req.getSource() : "AGENT_TOOL", 0L, "系统");
    }

    /**
     * 当前登录用户手动创建工单。
     * 租户、用户信息都从 UserContext 取（网关透传的请求头），来源固定 USER_MANUAL。
     */
    @Transactional
    public Ticket createManual(CreateTicketRequest req) {
        AuthUser user = UserContext.require();
        return doCreate(req, user.getTenantId(), user.getUserId(), user.getUsername(),
                "USER_MANUAL", user.getUserId(), user.getUsername());
    }

    /**
     * 创建工单的公共逻辑（内部建单和手动建单共用）。
     *
     * @param source       工单来源：AGENT_TOOL / AI_FALLBACK / USER_MANUAL
     * @param operatorId   写日志时的操作人 ID
     * @param operatorName 写日志时的操作人名称
     */
    private Ticket doCreate(CreateTicketRequest req, Long tenantId, Long userId, String username,
                            String source, Long operatorId, String operatorName) {
        if (req.getSubject() == null || req.getSubject().isBlank()) {
            throw new BizException("工单主题不能为空");
        }
        // 优先级归一化：转大写，非法值回退为 MEDIUM
        String priority = req.getPriority() == null ? "MEDIUM" : req.getPriority().trim().toUpperCase();
        if (!PRIORITIES.contains(priority)) {
            priority = "MEDIUM";
        }
        Ticket ticket = new Ticket();
        // 工单号：TK + 年月日时分秒 + 3 位随机数，例如 TK20261226124154978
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
        // 新工单初始状态固定为待分配
        ticket.setStatus(TicketStatus.CREATED.name());
        ticketMapper.insert(ticket);
        // 写第一条流转日志：无前置状态 -> CREATED
        addLog(ticket.getId(), TicketAction.CREATE, null, TicketStatus.CREATED.name(), operatorId, operatorName,
                "来源：" + source);
        // 重新查一次，拿到数据库里的完整字段（含创建时间等）
        return ticketMapper.findById(ticket.getId(), tenantId);
    }

    /**
     * 分配工单：CREATED → ASSIGNED（仅 ADMIN / AGENT）
     */
    @Transactional
    public Ticket assign(Long id, AssignRequest req) {
        // 1. 权限校验：必须是管理员或客服
        AuthUser op = requireAgent();
        if (req.getAssigneeId() == null) {
            throw new BizException("请选择处理人");
        }
        // 2. 查工单（带租户隔离）
        Ticket ticket = requireTicket(id, op.getTenantId());
        // 3. 状态机判断：当前状态能否执行“分配”，并得到目标状态 ASSIGNED
        TicketStatus next = TicketStateMachine.next(TicketStatus.valueOf(ticket.getStatus()), TicketAction.ASSIGN, null);
        // 没传处理人姓名就默认“客服 + ID”
        String assigneeName = req.getAssigneeName() != null && !req.getAssigneeName().isBlank()
                ? req.getAssigneeName() : "客服" + req.getAssigneeId();
        // 4. 乐观更新：SQL 里带 and status = 'CREATED'
        int rows = ticketMapper.assign(id, op.getTenantId(), req.getAssigneeId(), assigneeName);
        // 5. 影响行数不是 1，说明状态被别人改了，抛异常让前端刷新
        assertUpdated(rows, ticket);
        // 6. 写流转日志
        addLog(id, TicketAction.ASSIGN, ticket.getStatus(), next.name(), op.getUserId(), op.getUsername(),
                "分配给 " + assigneeName);
        // 7. 返回最新工单
        return ticketMapper.findById(id, op.getTenantId());
    }

    /**
     * 开始处理：ASSIGNED → PROCESSING（仅 ADMIN / AGENT）
     */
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

    /**
     * 处理完成：PROCESSING → RESOLVED（仅 ADMIN / AGENT），必须填写处理结果
     */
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

    /**
     * 回访：RESOLVED → CLOSED（满意）/ PROCESSING（不满意，退回重处理）
     */
    @Transactional
    public Ticket followUp(Long id, FollowUpRequest req) {
        AuthUser op = requireAgent();
        Ticket ticket = requireTicket(id, op.getTenantId());
        // 状态机里会校验 satisfied 不能为 null，并根据满意与否返回 CLOSED 或 PROCESSING
        TicketStatus next = TicketStateMachine.next(TicketStatus.valueOf(ticket.getStatus()), TicketAction.FOLLOW_UP, req.getSatisfied());
        String remark = req.getRemark() == null ? "" : req.getRemark().trim();
        // 满意走关闭 SQL，不满意走退回 SQL（会清空 resolution 和 resolved_at）
        int rows = Boolean.TRUE.equals(req.getSatisfied())
                ? ticketMapper.closeByFollowUp(id, op.getTenantId(), remark)
                : ticketMapper.reopenByFollowUp(id, op.getTenantId(), remark);
        assertUpdated(rows, ticket);
        String actionText = Boolean.TRUE.equals(req.getSatisfied()) ? "回访满意，工单关闭" : "回访不满意，重新处理";
        addLog(id, TicketAction.FOLLOW_UP, ticket.getStatus(), next.name(), op.getUserId(), op.getUsername(),
                actionText + (remark.isEmpty() ? "" : "：" + remark));
        return ticketMapper.findById(id, op.getTenantId());
    }

    /**
     * 分页查询工单列表。
     * 权限：普通用户（USER）只能看自己的工单，所以 filterUserId 传自己的 userId；
     * ADMIN / AGENT 传 null，可以看本租户全部工单。
     */
    public PageResult<Ticket> list(String status, String keyword, int page, int size) {
        AuthUser user = UserContext.require();
        Long filterUserId = "USER".equalsIgnoreCase(user.getRole()) ? user.getUserId() : null;
        // 页码从 1 开始，换算成 SQL 的 offset（从 0 开始）
        int offset = Math.max(0, (page - 1) * size);
        List<Ticket> rows = ticketMapper.list(user.getTenantId(), status, keyword, filterUserId, offset, size);
        // 同样的筛选条件再查一次总数，用于分页
        long total = ticketMapper.count(user.getTenantId(), status, keyword, filterUserId);
        return PageResult.of(total, rows);
    }

    /**
     * 工单详情：工单 + 流转日志。
     * 普通用户只能看自己的工单，否则 403。
     */
    public TicketDetail detail(Long id) {
        AuthUser user = UserContext.require();
        Ticket ticket = requireTicket(id, user.getTenantId());
        if ("USER".equalsIgnoreCase(user.getRole()) && !ticket.getUserId().equals(user.getUserId())) {
            throw new BizException(403, "无权查看该工单");
        }
        return new TicketDetail(ticket, ticketLogMapper.listByTicketId(id));
    }

    /**
     * 统计当前租户各状态的工单数量。
     * 先把 5 个状态都初始化为 0（保证没有工单的状态也返回 0），再用数据库 group by 的结果覆盖。
     */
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

    /** 按 id + 租户查工单，查不到抛 404 */
    private Ticket requireTicket(Long id, Long tenantId) {
        Ticket ticket = ticketMapper.findById(id, tenantId);
        if (ticket == null) {
            throw new BizException(404, "工单不存在");
        }
        return ticket;
    }

    /** 校验当前登录用户不是普通用户（即 ADMIN / AGENT），否则抛 403 */
    private AuthUser requireAgent() {
        AuthUser user = UserContext.require();
        if ("USER".equalsIgnoreCase(user.getRole())) {
            throw new BizException(403, "仅管理员或客服可操作工单");
        }
        return user;
    }

    /** 乐观更新结果校验：影响行数必须为 1，否则说明工单状态在并发操作中被别人改了 */
    private void assertUpdated(int rows, Ticket ticket) {
        if (rows != 1) {
            throw new BizException("工单状态已变更，请刷新后重试（当前状态：" + TicketStatus.labelOf(ticket.getStatus()) + "）");
        }
    }

    /** 写一条工单流转日志 */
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
