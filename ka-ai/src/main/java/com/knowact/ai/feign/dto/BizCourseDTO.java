package com.knowact.ai.feign.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class BizCourseDTO {
    private Long id;
    private String name;
    private String category;
    private String teacher;
    private BigDecimal price;
    private Integer stock;
    private String status;
    private String description;
}
