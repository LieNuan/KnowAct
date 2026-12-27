package com.knowact.eval.dto;

import lombok.Data;

/**
 * 审核通过待补充问答的请求体：可选指定目标知识库
 */
@Data
public class ApproveRequest {
    /** 要写入的知识库 ID，不传则使用问答上已关联的 kbId */
    private Long kbId;
}
