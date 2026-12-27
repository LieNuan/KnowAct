package com.knowact.knowledge.dto;

import lombok.Data;

/**
 * 评测检索请求体（POST /internal/eval/search，ka-eval 逐题调用）。
 */
@Data
public class EvalSearchRequest {
    /** build-index 返回的索引 key */
    private String indexKey;
    /** 评测题目文本 */
    private String query;
    /** 返回条数，默认 5 */
    private Integer topK;
    /** 检索模式：hybrid / vector / keyword */
    private String mode;
    /** hybrid 模式下向量权重，默认 0.6 */
    private Double vectorWeight;
}
