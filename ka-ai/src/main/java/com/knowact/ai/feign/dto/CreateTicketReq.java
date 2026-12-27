package com.knowact.ai.feign.dto;

import lombok.Data;

/**
 * 调用 ka-ticket 内部建单接口的请求体
 */
@Data
public class CreateTicketReq {
    private Long tenantId;
    private Long userId;
    private String username;
    /** 工单来源：AGENT_TOOL 模型工具建单 / AI_FALLBACK 低置信兜底 / USER_MANUAL 用户主动转人工 */
    private String source;
    /** 关联的 AI 会话 ID */
    private Long sessionId;
    /** 关联的助手消息 ID */
    private Long messageId;
    /** 工单主题 */
    private String subject;
    /** 工单详细描述 */
    private String description;
    /** 优先级：LOW / MEDIUM / HIGH */
    private String priority;
}
