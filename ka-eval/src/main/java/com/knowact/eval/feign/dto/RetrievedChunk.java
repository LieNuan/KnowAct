package com.knowact.eval.feign.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * ka-knowledge「评测检索」接口返回的单条召回切片
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RetrievedChunk {
    /** 切片 ID */
    private Long chunkId;
    /** 所属文档 ID */
    private Long docId;
    /** 所属文档名（用于与期望文档名比对判定命中） */
    private String docName;
    /** 所属知识库 ID */
    private Long kbId;
    /** 切片在文档中的序号 */
    private Integer chunkIndex;
    /** 切片文本内容 */
    private String content;
    /** 融合后的最终得分 */
    private double score;
    /** 向量检索得分 */
    private double vectorScore;
    /** 关键词检索得分 */
    private double keywordScore;
}
