package com.knowact.knowledge.dto;

import lombok.Data;

/**
 * QA 文档入库请求体（POST /internal/kb/qa-doc，ka-eval 审核通过待补充问答后调用）。
 */
@Data
public class QaDocRequest {
    /** 租户 ID，必填 */
    private Long tenantId;
    /** 目标知识库 ID，必填 */
    private Long kbId;
    /** 问题，必填 */
    private String question;
    /** 答案，必填 */
    private String answer;
    /** 可选文档名，不填取问题前 24 个字 + .md */
    private String title;
}
