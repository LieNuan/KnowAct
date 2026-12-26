package com.knowact.eval.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PendingQa {
    private Long id;
    private Long tenantId;
    private Long kbId;
    private String question;
    private String answer;
    private Long sourceFeedbackId;
    private String status;
    private Long convertedDocId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
