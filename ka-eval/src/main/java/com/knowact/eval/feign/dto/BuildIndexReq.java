package com.knowact.eval.feign.dto;

import lombok.Data;

@Data
public class BuildIndexReq {
    private Long tenantId;
    private Long kbId;
    private String embeddingModel;
    private String chunkStrategy;
    private Integer chunkSize;
    private Integer chunkOverlap;
}
