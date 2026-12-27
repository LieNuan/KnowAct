package com.knowact.eval.feign.dto;

import lombok.Data;

/**
 * 调用 ka-knowledge「创建 QA 文档」接口的请求体
 */
@Data
public class QaDocReq {
    /** 租户 ID */
    private Long tenantId;
    /** 目标知识库 ID */
    private Long kbId;
    /** 问答的问题 */
    private String question;
    /** 问答的答案 */
    private String answer;
    /** 文档标题（可选，不传由知识库服务生成） */
    private String title;
}
