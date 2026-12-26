package com.knowact.knowledge.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class KbChunk {
    private Long id;
    private Long kbId;
    private Long docId;
    private Long tenantId;
    private Integer chunkIndex;
    private String content;
    private Integer charCount;
    private String embedding;
    private String embeddingModel;
    private Integer dim;
    private String metadata;
    private LocalDateTime createdAt;
    /** 非表字段：关联查询出的文档名称 */
    private String docName;
}
