package com.knowact.knowledge.dto;

import lombok.Data;

/**
 * 切片预览请求体（POST /api/knowledge/chunk-preview）。
 * text 与 docId 二选一：要么直接传文本，要么传已入库文档的 id 用其全文。
 */
@Data
public class ChunkPreviewRequest {
    /** 直接预览文本（与 docId 二选一） */
    private String text;
    /** 对知识库文档全文做切片预览（与 text 二选一） */
    private Long docId;
    /** 切片策略，默认 recursive */
    private String strategy;
    /** 切片大小，默认 500 */
    private Integer chunkSize;
    /** 切片重叠，默认 80 */
    private Integer chunkOverlap;
}
