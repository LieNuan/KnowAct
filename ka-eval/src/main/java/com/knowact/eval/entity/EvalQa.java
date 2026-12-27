package com.knowact.eval.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评测题目实体（表 t_eval_qa）：一道问题 + 判定命中用的期望文档名/关键词
 */
@Data
public class EvalQa {
    /** 主键 ID */
    private Long id;
    /** 所属评测集 ID */
    private Long datasetId;
    /** 所属租户 ID */
    private Long tenantId;
    /** 测试问题 */
    private String question;
    /** 期望答案（展示与人工参考用，不参与自动打分） */
    private String expectedAnswer;
    /** JSON 数组：标准答案所在文档名 */
    private String expectedDocNames;
    /** JSON 数组：答案关键词 */
    private String expectedKeywords;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
