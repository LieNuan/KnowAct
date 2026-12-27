package com.knowact.ai.feign.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 知识库检索返回的单个切片
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RetrievedChunk {
    /** 切片 ID */
    private Long chunkId;
    /** 所属文档 ID */
    private Long docId;
    /** 所属文档名称（用于引用溯源展示） */
    private String docName;
    /** 所属知识库 ID */
    private Long kbId;
    /** 切片在文档中的序号 */
    private Integer chunkIndex;
    /** 切片原文内容 */
    private String content;
    /** 融合后的综合得分 */
    private double score;
    /** 向量相似度得分 */
    private double vectorScore;
    /** 关键词（BM25）得分 */
    private double keywordScore;
}
