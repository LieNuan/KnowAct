package com.knowact.biz.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 模拟课程实体，对应数据库表 t_biz_course（含库存）。
 * 给 AI 工具 query_course_stock 查询课程价格、讲师和剩余名额用。
 */
@Data
public class BizCourse {
    /** 主键，自增 */
    private Long id;
    /** 所属租户 ID，租户隔离字段 */
    private Long tenantId;
    /** 课程名称 */
    private String name;
    /** 课程分类，如“人工智能” */
    private String category;
    /** 讲师姓名 */
    private String teacher;
    /** 课程价格 */
    private BigDecimal price;
    /** 剩余名额（库存），0 表示已满 */
    private Integer stock;
    /** 课程状态，如 SOLD_OUT（已售罄） */
    private String status;
    /** 课程介绍 */
    private String description;
    /** 最后更新时间 */
    private LocalDateTime updatedAt;
}
