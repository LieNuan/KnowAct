package com.knowact.knowledge.retrieval;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 检索索引中的切片（可用于数据库切片或评测时内存重建的切片）。
 * 是 KbChunk 的轻量版：只保留检索需要的字段，向量直接是 float[]，不用再解析 JSON。
 */
@Data
@NoArgsConstructor
public class IndexChunk {
    /** 切片 ID（评测内存索引里没有数据库 ID，为 null） */
    private Long chunkId;
    /** 所属文档 ID */
    private Long docId;
    /** 文档名称（用于引用溯源展示） */
    private String docName;
    /** 所属知识库 ID */
    private Long kbId;
    /** 切片在文档内的序号 */
    private int chunkIndex;
    /** 切片原文 */
    private String content;
    /** 向量（float 数组） */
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
