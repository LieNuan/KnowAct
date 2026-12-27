package com.knowact.ai.feign.dto;

import lombok.Data;

import java.util.List;

/**
 * 调用 ka-knowledge 检索接口的请求参数（与 ka-knowledge 的检索请求字段保持一致）
 */
@Data
public class RetrieveReq {
    /** 租户 ID，用于知识库数据隔离 */
    private Long tenantId;
    /** 知识库 ID 列表，为空表示检索该租户下全部知识库 */
    private List<Long> kbIds;
    /** 检索问题/关键词 */
    private String query;
    /** 返回的切片数量上限 */
    private Integer topK;
    /** 检索模式：hybrid 混合检索（向量 + 关键词） */
    private String mode;
    /** 混合检索中向量得分的权重（0~1，关键词权重为 1 - 该值） */
    private Double vectorWeight;
    /** 最低得分阈值，低于该分数的切片会被过滤 */
    private Double minScore;
}
