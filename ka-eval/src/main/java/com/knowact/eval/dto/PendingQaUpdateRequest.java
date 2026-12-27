package com.knowact.eval.dto;

import lombok.Data;

/**
 * 编辑待补充问答的请求体：为空的字段保留原值
 */
@Data
public class PendingQaUpdateRequest {
    /** 修改后的问题 */
    private String question;
    /** 修改后的答案 */
    private String answer;
    /** 修改后的目标知识库 ID */
    private Long kbId;
}
