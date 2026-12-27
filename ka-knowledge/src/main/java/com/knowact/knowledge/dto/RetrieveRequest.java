package com.knowact.knowledge.dto;

import lombok.Data;

import java.util.List;

/**
 * 运行时检索请求体（POST /internal/retrieve，ka-ai 调用）。
 */
@Data
public class RetrieveRequest {
    /** 租户 ID，必填 */
    private Long tenantId;
    /** 限定检索的知识库 ID 列表；为空表示租户下全部知识库 */
    private List<Long> kbIds;
    /** 查询文本，必填 */
    private String query;
    /** 返回条数，默认 5 */
    private Integer topK;
    /** 检索模式：hybrid（默认）/ vector / keyword */
    private String mode;
    /** hybrid 模式下向量得分权重，默认 0.6 */
    private Double vectorWeight;
    /** 最低综合得分阈值，默认 0（不过滤） */
    private Double minScore;
}
