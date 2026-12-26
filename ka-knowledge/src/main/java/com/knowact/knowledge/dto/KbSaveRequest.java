package com.knowact.knowledge.dto;

import lombok.Data;

@Data
public class KbSaveRequest {
    private String name;
    private String description;
    private String embeddingModel;
    private String chunkStrategy;
    private Integer chunkSize;
    private Integer chunkOverlap;
}
