package com.knowact.knowledge.dto;

import lombok.Data;

@Data
public class ChunkPreviewRequest {
    /** 直接预览文本（与 docId 二选一） */
    private String text;
    /** 对知识库文档全文做切片预览（与 text 二选一） */
    private Long docId;
    private String strategy;
    private Integer chunkSize;
    private Integer chunkOverlap;
}
