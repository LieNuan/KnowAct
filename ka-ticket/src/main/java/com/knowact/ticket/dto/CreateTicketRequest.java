package com.knowact.ticket.dto;

import lombok.Data;

@Data
public class CreateTicketRequest {
    /** 以下 4 个字段仅内部接口（AI 工具/其他服务）使用 */
    private Long tenantId;
    private Long userId;
    private String username;
    private String source;

    private Long sessionId;
    private Long messageId;
    private String subject;
    private String description;
    private String priority;
}
