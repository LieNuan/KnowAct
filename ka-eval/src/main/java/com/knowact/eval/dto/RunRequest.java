package com.knowact.eval.dto;

import lombok.Data;

@Data
public class RunRequest {
    private Long datasetId;
    private Long kbId;
    private String name;
    private String embeddingModel;
    private String chunkStrategy;
    private Integer chunkSize;
    private Integer chunkOverlap;
    private Integer topK;
    private String mode;
    private Double vectorWeight;
}
