package com.knowact.eval.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 待补充问答实体（表 t_pending_qa）：由反馈沉淀而来，审核通过后写入知识库
 */
@Data
public class PendingQa {
    /** 主键 ID */
    private Long id;
    /** 所属租户 ID */
    private Long tenantId;
    /** 计划写入的目标知识库 ID（可为空，审核时再选） */
    private Long kbId;
    /** 问题 */
    private String question;
    /** 答案 */
    private String answer;
    /** 来源反馈 ID（t_feedback 主键） */
    private Long sourceFeedbackId;
    /** 状态：PENDING 待审核 / CONVERTED 已入库 / REJECTED 已驳回 */
    private String status;
    /** 入库后生成的文档 ID（t_kb_document 主键） */
    private Long convertedDocId;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}
