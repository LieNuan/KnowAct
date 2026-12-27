package com.knowact.ai.feign.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ka-biz 返回的订单信息（工具 query_order 使用）
 */
@Data
public class BizOrderDTO {
    private Long id;
    private String orderNo;
    private String productName;
    private BigDecimal amount;
    private String status;
    private String logistics;
    private LocalDateTime createdAt;
}
