package com.knowact.ticket.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工单实体，对应数据库表 t_ticket。
 */
@Data
public class Ticket {
    /** 主键，自增 */
    private Long id;
    /** 工单号，格式 TK + 年月日时分秒 + 3 位随机数，如 TK20261226124154978 */
    private String ticketNo;
    /** 所属租户 ID，租户隔离字段 */
    private Long tenantId;
    /** 创建工单的用户 ID */
    private Long userId;
    /** 创建工单的用户名 */
    private String username;
    /** 关联的 AI 会话 ID（转人工时带上，可为空） */
    private Long sessionId;
    /** 关联的 AI 消息 ID（可为空） */
    private Long messageId;
    /** 工单来源：AI_FALLBACK（AI 低置信自动建单）/ USER_MANUAL（用户手动/转人工）/ AGENT_TOOL（模型调 create_ticket 工具） */
    private String source;
    /** 工单主题 */
    private String subject;
    /** 工单详细描述 */
    private String description;
    /** 优先级：LOW / MEDIUM / HIGH，默认 MEDIUM */
    private String priority;
    /** 当前状态：CREATED / ASSIGNED / PROCESSING / RESOLVED / CLOSED */
    private String status;
    /** 处理人（客服）的用户 ID */
    private Long assigneeId;
    /** 处理人姓名 */
    private String assigneeName;
    /** 处理结果说明（处理完成时填写） */
    private String resolution;
    /** 回访满意度：1 满意 / 0 不满意，未回访时为 null */
    private Integer satisfied;
    /** 回访备注 */
    private String followUpRemark;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 分配时间 */
    private LocalDateTime assignedAt;
    /** 处理完成时间 */
    private LocalDateTime resolvedAt;
    /** 关闭时间 */
    private LocalDateTime closedAt;
    /** 最后更新时间 */
    private LocalDateTime updatedAt;
}
