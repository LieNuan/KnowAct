package com.knowact.knowledge.dto;

import lombok.Data;

/**
 * 评测重建索引请求体（POST /internal/eval/build-index，ka-eval 调用）。
 */
@Data
public class BuildIndexRequest {
    /** 租户 ID，必填 */
    private Long tenantId;
    /** 知识库 ID，必填 */
    private Long kbId;
    /** 评测使用的 Embedding 模型 */
    private String embeddingModel;
    /** 评测使用的切片策略 */
    private String chunkStrategy;
    /** 评测使用的切片大小 */
    private Integer chunkSize;
    /** 评测使用的切片重叠 */
    private Integer chunkOverlap;
}
