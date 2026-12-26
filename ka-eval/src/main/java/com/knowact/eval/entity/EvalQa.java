package com.knowact.eval.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class EvalQa {
    private Long id;
    private Long datasetId;
    private Long tenantId;
    private String question;
    private String expectedAnswer;
    /** JSON 数组：标准答案所在文档名 */
    private String expectedDocNames;
    /** JSON 数组：答案关键词 */
    private String expectedKeywords;
    private LocalDateTime createdAt;
}
