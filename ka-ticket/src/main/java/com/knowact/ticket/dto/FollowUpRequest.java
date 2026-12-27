package com.knowact.ticket.dto;

import lombok.Data;

/**
 * 回访工单的请求体（POST /api/ticket/{id}/follow-up）。
 * 示例：{"satisfied":true,"remark":"回访满意"}
 */
@Data
public class FollowUpRequest {
    /** true 满意关闭；false 不满意重新处理（必填，状态机里会校验不能为 null） */
    private Boolean satisfied;
    /** 回访备注，可选 */
    private String remark;
}
