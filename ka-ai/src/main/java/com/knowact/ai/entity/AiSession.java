package com.knowact.ai.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AiSession {
    private Long id;
    private Long tenantId;
    private Long userId;
    private String username;
    private String title;
    private String channel;
    private Integer messageCount;
    private Double lastConfidence;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
