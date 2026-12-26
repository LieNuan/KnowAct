package com.knowact.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 引用溯源片段（回答中的 [1][2] 对应 index）
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Citation {
    private int index;
    private Long chunkId;
    private Long docId;
    private String docName;
    private Long kbId;
    private String content;
    private double score;
    private double vectorScore;
    private double keywordScore;
    /** 回答正文是否实际引用了该片段（包含 [index] 标记） */
    private boolean used;
}
