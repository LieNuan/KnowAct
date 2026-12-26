package com.knowact.knowledge.retrieval;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 检索索引中的切片（可用于数据库切片或评测时内存重建的切片）
 */
@Data
@NoArgsConstructor
public class IndexChunk {
    private Long chunkId;
    private Long docId;
    private String docName;
    private Long kbId;
    private int chunkIndex;
    private String content;
    private float[] vector;
    /** 缓存分词结果，避免同一查询重复分词 */
    private List<String> tokens;
    /** 生成该向量的 Embedding 模型 */
    private String embeddingModel;

    public IndexChunk(Long chunkId, Long docId, String docName, Long kbId, int chunkIndex, String content, float[] vector, String embeddingModel) {
        this.chunkId = chunkId;
        this.docId = docId;
        this.docName = docName;
        this.kbId = kbId;
        this.chunkIndex = chunkIndex;
        this.content = content;
        this.vector = vector;
        this.embeddingModel = embeddingModel;
    }
}
