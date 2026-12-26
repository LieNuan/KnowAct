package com.knowact.ai.feign.dto;

import lombok.Data;

@Data
public class CreateTicketReq {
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
