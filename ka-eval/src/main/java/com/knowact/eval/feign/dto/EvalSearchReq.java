package com.knowact.eval.feign.dto;

import lombok.Data;

/**
 * 调用 ka-knowledge「评测检索」接口的请求体
 */
@Data
public class EvalSearchReq {
    /** 评测索引标识（由 build-index 接口返回） */
    private String indexKey;
    /** 检索问题 */
    private String query;
    /** 返回的切片数量 */
    private Integer topK;
    /** 检索模式：hybrid / vector / keyword */
    private String mode;
    /** 混合检索时向量得分权重 */
    private Double vectorWeight;
}
