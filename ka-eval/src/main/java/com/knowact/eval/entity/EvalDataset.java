package com.knowact.eval.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评测集实体（表 t_eval_dataset）：一组绑定到某个知识库的测试题集合
 */
@Data
public class EvalDataset {
    /** 主键 ID */
    private Long id;
    /** 所属租户 ID */
    private Long tenantId;
    /** 关联的知识库 ID */
    private Long kbId;
    /** 评测集名称 */
    private String name;
    /** 评测集说明 */
    private String description;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
