package com.knowact.eval.dto;

import lombok.Data;

import java.util.List;

/**
 * 新增/修改评测题目的请求体
 */
@Data
public class EvalQaRequest {
    /** 所属评测集 ID（新增时必填） */
    private Long datasetId;
    /** 测试问题（新增时必填） */
    private String question;
    /** 期望答案 */
    private String expectedAnswer;
    /** 标准答案所在文档名列表（用于判定 Recall@K / 命中率） */
    private List<String> expectedDocNames;
    /** 答案关键词列表（用于关键词命中率） */
    private List<String> expectedKeywords;
}
