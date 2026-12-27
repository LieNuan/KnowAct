package com.knowact.eval.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 评测运行记录实体（表 t_eval_run）：保存一次评测的参数、汇总指标和逐题明细
 */
@Data
public class EvalRun {
    /** 主键 ID */
    private Long id;
    /** 所属租户 ID */
    private Long tenantId;
    /** 使用的评测集 ID */
    private Long datasetId;
    /** 评测针对的知识库 ID */
    private Long kbId;
    /** 评测名称（未指定时自动拼接） */
    private String name;
    /** 本次评测使用的 Embedding 模型名 */
    private String embeddingModel;
    /** 分块策略：recursive / sentence / fixed / qa */
    private String chunkStrategy;
    /** 分块大小（字符数） */
    private Integer chunkSize;
    /** 相邻分块重叠字符数 */
    private Integer chunkOverlap;
    /** 每道题召回的切片数量 */
    private Integer topK;
    /** 检索模式：hybrid 混合 / vector 纯向量 / keyword 关键词 */
    private String mode;
    /** 混合检索时向量得分的权重（0~1） */
    private Double vectorWeight;
    /** 评测索引切片总数 */
    private Integer chunkCount;
    /** 评测题目数量 */
    private Integer qaCount;
    /** Recall@K：topK 内至少命中一条相关结果的题目占比 */
    private Double recallAtK;
    /** Hit@1：第一条结果就命中的题目占比 */
    private Double hitRate;
    /** MRR：第一个相关结果排名倒数的平均值 */
    private Double mrr;
    /** 关键词命中率 */
    private Double keywordHitRate;
    /** 平均每题检索耗时（毫秒） */
    private Integer avgLatencyMs;
    /** 状态：RUNNING / DONE / FAILED */
    private String status;
    /** 失败原因（仅 FAILED 时有值） */
    private String errorMsg;
    /** 逐题评测明细 JSON（包含每题检索结果、命中情况、耗时） */
    private String detail;
    /** 发起人用户 ID */
    private Long createdBy;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
