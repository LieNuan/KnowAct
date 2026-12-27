package com.knowact.knowledge.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识库实体，对应数据库表 t_knowledge_base。
 * 一个知识库属于一个租户，包含若干文档，文档被切成若干切片。
 */
@Data
public class KnowledgeBase {
    /** 主键，自增 */
    private Long id;
    /** 所属租户 ID，租户隔离字段 */
    private Long tenantId;
    /** 知识库名称 */
    private String name;
    /** 描述 */
    private String description;
    /** 默认 Embedding 模型名，如 text-embedding-v3 */
    private String embeddingModel;
    /** 默认切片策略：fixed / sentence / recursive / qa */
    private String chunkStrategy;
    /** 默认切片大小（字符数） */
    private Integer chunkSize;
    /** 默认切片重叠（字符数） */
    private Integer chunkOverlap;
    /** 文档数量（冗余统计字段，由 updateStats 刷新） */
    private Integer docCount;
    /** 切片数量（冗余统计字段，由 updateStats 刷新） */
    private Integer chunkCount;
    /** 创建人用户 ID */
    private Long createdBy;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}
