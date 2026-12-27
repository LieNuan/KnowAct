package com.knowact.knowledge.dto;

import lombok.Data;

/**
 * 文本新建文档请求体（POST /api/knowledge/bases/{kbId}/documents/text）。
 */
@Data
public class TextDocumentRequest {
    /** 文档名称，可选，不填自动生成“文本_时间戳.md” */
    private String name;
    /** 文档正文，必填 */
    private String content;
    /** 可选：覆盖知识库默认切片策略 */
    private String strategy;
    /** 可选：覆盖知识库默认切片大小 */
    private Integer chunkSize;
    /** 可选：覆盖知识库默认切片重叠 */
    private Integer chunkOverlap;
}
