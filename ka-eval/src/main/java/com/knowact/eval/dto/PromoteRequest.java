package com.knowact.eval.dto;

import lombok.Data;

/**
 * 反馈沉淀为待补充问答的请求体：可选指定目标知识库
 */
@Data
public class PromoteRequest {
    /** 目标知识库 ID（可选） */
    private Long kbId;
}
