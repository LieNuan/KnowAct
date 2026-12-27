package com.knowact.eval.dto;

import lombok.Data;

/**
 * 发起评测的请求体：除 datasetId 外都可选，未传时由 EvalService 取默认值
 */
@Data
public class RunRequest {
    /** 使用的评测集 ID（必填） */
    private Long datasetId;
    /** 评测目标知识库 ID，不传则用评测集绑定的知识库 */
    private Long kbId;
    /** 评测名称，不传则自动拼接 */
    private String name;
    /** Embedding 模型名，不传则取 ka-knowledge 默认模型 */
    private String embeddingModel;
    /** 分块策略，默认 recursive */
    private String chunkStrategy;
    /** 分块大小，默认 500 */
    private Integer chunkSize;
    /** 分块重叠，默认 80 */
    private Integer chunkOverlap;
    /** 每道题召回切片数，默认 5 */
    private Integer topK;
    /** 检索模式，默认 hybrid */
    private String mode;
    /** 向量权重，默认 0.6 */
    private Double vectorWeight;
}
