package com.knowact.ticket.dto;

import lombok.Data;

/**
 * 分配工单的请求体（POST /api/ticket/{id}/assign）。
 * 示例：{"assigneeId":2,"assigneeName":"客服小艾"}
 */
@Data
public class AssignRequest {
    /** 处理人（客服）的用户 ID，必填 */
    private Long assigneeId;
    /** 处理人姓名，可选；不填默认“客服 + ID” */
    private String assigneeName;
}
