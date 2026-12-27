package com.knowact.ai.feign.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * ka-biz 返回的课程信息（工具 query_course_stock 使用）
 */
@Data
public class BizCourseDTO {
    private Long id;
    private String name;
    private String category;
    private String teacher;
    private BigDecimal price;
    /** 剩余名额（库存） */
    private Integer stock;
    private String status;
    private String description;
}
