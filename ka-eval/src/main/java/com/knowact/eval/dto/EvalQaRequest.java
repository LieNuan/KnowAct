package com.knowact.eval.dto;

import lombok.Data;

import java.util.List;

@Data
public class EvalQaRequest {
    private Long datasetId;
    private String question;
    private String expectedAnswer;
    /** 标准答案所在文档名列表（用于判定 Recall@K / 命中率） */
    private List<String> expectedDocNames;
    /** 答案关键词列表（用于关键词命中率） */
    private List<String> expectedKeywords;
}
