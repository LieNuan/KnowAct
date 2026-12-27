package com.knowact.ticket.dto;

import lombok.Data;

/**
 * 处理完成工单的请求体（POST /api/ticket/{id}/resolve）。
 * 示例：{"resolution":"已联系用户并处理完成"}
 */
@Data
public class ResolveRequest {
    /** 处理结果说明，必填 */
    private String resolution;
}
