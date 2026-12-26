package com.knowact.biz.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class BizCourse {
    private Long id;
    private Long tenantId;
    private String name;
    private String category;
    private String teacher;
    private BigDecimal price;
    private Integer stock;
    private String status;
    private String description;
    private LocalDateTime updatedAt;
}
