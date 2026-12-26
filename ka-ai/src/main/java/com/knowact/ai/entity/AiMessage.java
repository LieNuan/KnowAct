package com.knowact.ai.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AiMessage {
    private Long id;
    private Long sessionId;
    private Long tenantId;
    private Long userId;
    private String role;
    private String content;
    private String citations;
    private String toolCalls;
    private Double confidence;
    private Integer needHuman;
    private Long ticketId;
    private String ticketNo;
    private Integer latencyMs;
    private LocalDateTime createdAt;
}
