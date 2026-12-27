package com.knowact.eval.feign.dto;

import lombok.Data;

/**
 * 调用 ka-knowledge「构建评测索引」接口的请求体
 */
@Data
public class BuildIndexReq {
    /** 租户 ID */
    private Long tenantId;
    /** 知识库 ID */
    private Long kbId;
    /** 本次评测使用的 Embedding 模型名 */
    private String embeddingModel;
    /** 分块策略 */
    private String chunkStrategy;
    /** 分块大小 */
    private Integer chunkSize;
    /** 分块重叠 */
    private Integer chunkOverlap;
}
