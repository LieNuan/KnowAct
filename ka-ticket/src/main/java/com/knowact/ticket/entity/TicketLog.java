package com.knowact.ticket.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 工单流转日志实体，对应数据库表 t_ticket_log。
 * 每次创建、分配、开始处理、处理完成、回访都会写一条，前端工单详情用时间线展示。
 */
@Data
public class TicketLog {
    /** 主键，自增 */
    private Long id;
    /** 所属工单 ID */
    private Long ticketId;
    /** 动作：CREATE / ASSIGN / START / RESOLVE / FOLLOW_UP */
    private String action;
    /** 动作执行前的状态（创建时为 null） */
    private String fromStatus;
    /** 动作执行后的状态 */
    private String toStatus;
    /** 操作人 ID（系统自动建单时为 0） */
    private Long operatorId;
    /** 操作人名称（系统自动建单时为“系统”） */
    private String operatorName;
    /** 备注说明，如“分配给 客服小艾” */
    private String remark;
    /** 记录时间 */
    private LocalDateTime createdAt;
}
