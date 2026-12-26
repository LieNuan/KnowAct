package com.knowact.eval.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class Feedback {
    private Long id;
    private Long tenantId;
    private Long messageId;
    private Long sessionId;
    private Long userId;
    private String username;
    private String type;
    private String reason;
    private String comment;
    private String correctedAnswer;
    private String question;
    private String answer;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
