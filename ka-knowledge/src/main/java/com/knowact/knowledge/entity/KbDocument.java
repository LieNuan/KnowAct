package com.knowact.knowledge.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class KbDocument {
    private Long id;
    private Long kbId;
    private Long tenantId;
    private String name;
    private String fileType;
    private String filePath;
    private Long fileSize;
    private String content;
    private String strategy;
    private Integer chunkSize;
    private Integer chunkOverlap;
    private String status;
    private String errorMsg;
    private Integer charCount;
    private Integer chunkCount;
    private Long createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
