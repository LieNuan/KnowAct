package com.knowact.biz.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class BizOrder {
    private Long id;
    private String orderNo;
    private Long tenantId;
    private Long userId;
    private String productName;
    private BigDecimal amount;
    private String status;
    private String logistics;
    private LocalDateTime createdAt;
}
