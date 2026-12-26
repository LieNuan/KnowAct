package com.knowact.ticket.dto;

import lombok.Data;

@Data
public class AssignRequest {
    private Long assigneeId;
    private String assigneeName;
}
