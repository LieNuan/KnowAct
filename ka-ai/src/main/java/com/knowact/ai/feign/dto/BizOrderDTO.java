package com.knowact.ai.feign.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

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
