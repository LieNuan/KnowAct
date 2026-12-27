package com.knowact.ticket.dto;

import lombok.Data;

/**
 * 创建工单的请求体，对外接口（用户手动建单）和内部接口（AI 工具/低置信兜底建单）共用。
 * 区别：对外接口的 tenantId / userId / username / source 由服务端从登录上下文和固定值填充，
 * 前端传了也不会用；内部接口没有登录上下文，必须由调用方在请求体里显式传入。
 */
@Data
public class CreateTicketRequest {
    /** 以下 4 个字段仅内部接口（AI 工具/其他服务）使用 */
    /** 租户 ID（内部接口必填） */
    private Long tenantId;
    /** 创建工单的用户 ID（内部接口必填） */
    private Long userId;
    /** 创建工单的用户名（内部接口可选，不填为“用户 + ID”） */
    private String username;
    /** 工单来源：AI_FALLBACK / USER_MANUAL / AGENT_TOOL（内部接口不填默认 AGENT_TOOL） */
    private String source;

    /** 关联的 AI 会话 ID（转人工时带上，可选） */
    private Long sessionId;
    /** 关联的 AI 消息 ID（可选） */
    private Long messageId;
    /** 工单主题，必填 */
    private String subject;
    /** 工单详细描述 */
    private String description;
    /** 优先级：LOW / MEDIUM / HIGH，不填或非法值默认 MEDIUM */
    private String priority;
}
