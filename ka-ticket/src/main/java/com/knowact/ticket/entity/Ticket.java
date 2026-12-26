package com.knowact.ticket.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class Ticket {
    private Long id;
    private String ticketNo;
    private Long tenantId;
    private Long userId;
    private String username;
    private Long sessionId;
    private Long messageId;
    private String source;
    private String subject;
    private String description;
    private String priority;
    private String status;
    private Long assigneeId;
    private String assigneeName;
    private String resolution;
    private Integer satisfied;
    private String followUpRemark;
    private LocalDateTime createdAt;
    private LocalDateTime assignedAt;
    private LocalDateTime resolvedAt;
    private LocalDateTime closedAt;
    private LocalDateTime updatedAt;
}
