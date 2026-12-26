package com.knowact.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class MessageVO {
    private Long id;
    private Long sessionId;
    private String role;
    private String content;
    private List<Citation> citations;
    private List<ToolInvocation> toolCalls;
    private Double confidence;
    private boolean needHuman;
    private Long ticketId;
    private String ticketNo;
    private Integer latencyMs;
    private LocalDateTime createdAt;
}
