package com.knowact.eval.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class EvalRun {
    private Long id;
    private Long tenantId;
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
    private Integer chunkCount;
    private Integer qaCount;
    private Double recallAtK;
    private Double hitRate;
    private Double mrr;
    private Double keywordHitRate;
    private Integer avgLatencyMs;
    private String status;
    private String errorMsg;
    private String detail;
    private Long createdBy;
    private LocalDateTime createdAt;
}
