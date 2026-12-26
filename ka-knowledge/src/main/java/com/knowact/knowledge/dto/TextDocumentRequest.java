package com.knowact.knowledge.dto;

import lombok.Data;

@Data
public class TextDocumentRequest {
    private String name;
    private String content;
    /** 可选：覆盖知识库默认切片策略 */
    private String strategy;
    private Integer chunkSize;
    private Integer chunkOverlap;
}
