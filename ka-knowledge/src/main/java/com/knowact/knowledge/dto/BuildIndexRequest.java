package com.knowact.knowledge.dto;

import lombok.Data;

@Data
public class BuildIndexRequest {
    private Long tenantId;
    private Long kbId;
    private String embeddingModel;
    private String chunkStrategy;
    private Integer chunkSize;
    private Integer chunkOverlap;
}
