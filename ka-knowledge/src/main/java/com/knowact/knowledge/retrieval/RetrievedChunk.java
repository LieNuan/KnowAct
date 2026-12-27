package com.knowact.knowledge.retrieval;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 检索结果（返回给 ka-ai / ka-eval 的单个片段）。
 * 同时带融合分、向量分、关键词分，前端和评测可以据此展示和统计。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RetrievedChunk {
    /** 切片 ID */
    private Long chunkId;
    /** 所属文档 ID */
    private Long docId;
    /** 文档名称，如“售后服务政策.md” */
    private String docName;
    /** 所属知识库 ID */
    private Long kbId;
    /** 切片在文档内的序号 */
    private Integer chunkIndex;
    /** 切片原文（AI 回答引用时展示的片段） */
    private String content;
    /** 融合得分 [0,1] */
    private double score;
    /** 向量余弦得分 [0,1] */
    private double vectorScore;
    /** BM25 归一化得分 [0,1] */
    private double keywordScore;
}
