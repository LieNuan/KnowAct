package com.knowact.knowledge.dto;

import lombok.Data;

/**
 * 新建/更新知识库的请求体（POST/PUT /api/knowledge/bases）。
 * 新建时只有 name 必填；更新时字段为空表示保留原值。
 */
@Data
public class KbSaveRequest {
    /** 知识库名称，新建时必填 */
    private String name;
    /** 描述 */
    private String description;
    /** Embedding 模型，默认 text-embedding-v3 */
    private String embeddingModel;
    /** 切片策略，默认 recursive */
    private String chunkStrategy;
    /** 切片大小（50~4000），默认 500 */
    private Integer chunkSize;
    /** 切片重叠（0~size-1），默认 80 */
    private Integer chunkOverlap;
}
