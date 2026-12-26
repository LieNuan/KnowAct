package com.knowact.ticket.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TicketLog {
    private Long id;
    private Long ticketId;
    private String action;
    private String fromStatus;
    private String toStatus;
    private Long operatorId;
    private String operatorName;
    private String remark;
    private LocalDateTime createdAt;
}
