package com.knowact.ai.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AiToolLog {
    private Long id;
    private Long tenantId;
    private Long sessionId;
    private String toolKey;
    private String arguments;
    private String result;
    private Integer success;
    private Integer durationMs;
    private LocalDateTime createdAt;
}
