package com.knowact.eval.feign.dto;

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
    private double score;
    private double vectorScore;
    private double keywordScore;
}
