package com.knowact.ticket.dto;

import lombok.Data;

@Data
public class FollowUpRequest {
    /** true 满意关闭；false 不满意重新处理 */
    private Boolean satisfied;
    private String remark;
}
