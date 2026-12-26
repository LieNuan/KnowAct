package com.knowact.knowledge.retrieval;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RetrievedChunk {
    private Long chunkId;
    private Long docId;
    private String docName;
    private Long kbId;
    private Integer chunkIndex;
    private String content;
    /** 融合得分 [0,1] */
    private double score;
    /** 向量余弦得分 [0,1] */
    private double vectorScore;
    /** BM25 归一化得分 [0,1] */
    private double keywordScore;
}
