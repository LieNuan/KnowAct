package com.knowact.ai.feign.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * ka-ticket 返回的工单信息（ka-ai 只需要这些字段）
 */
@Data
public class TicketDTO {
    private Long id;
    private String ticketNo;
    /** 工单状态：CREATED / ASSIGNED / PROCESSING / RESOLVED / CLOSED */
    private String status;
    private String subject;
    private String priority;
    private String source;
    private String assigneeName;
    private LocalDateTime createdAt;
}
