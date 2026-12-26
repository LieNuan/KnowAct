package com.knowact.ai.feign.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TicketDTO {
    private Long id;
    private String ticketNo;
    private String status;
    private String subject;
    private String priority;
    private String source;
    private String assigneeName;
    private LocalDateTime createdAt;
}
