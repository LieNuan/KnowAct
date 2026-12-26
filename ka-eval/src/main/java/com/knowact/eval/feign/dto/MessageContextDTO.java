package com.knowact.eval.feign.dto;

import lombok.Data;

@Data
public class MessageContextDTO {
    private Long messageId;
    private Long sessionId;
    private Long userId;
    private String question;
    private String answer;
    private Double confidence;
    private boolean needHuman;
    private String ticketNo;
}
