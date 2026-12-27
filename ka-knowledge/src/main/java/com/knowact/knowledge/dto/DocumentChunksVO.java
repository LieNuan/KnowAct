package com.knowact.knowledge.dto;

import com.knowact.knowledge.entity.KbChunk;
import com.knowact.knowledge.entity.KbDocument;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 文档切片查询响应体（GET /api/knowledge/documents/{id}/chunks）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentChunksVO {
    /** 文档基本信息 */
    private KbDocument doc;
    /** 该文档的切片列表（不含向量数组） */
    private List<KbChunk> chunks;
}
