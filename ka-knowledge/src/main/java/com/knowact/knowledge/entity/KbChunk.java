package com.knowact.knowledge.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识切片实体，对应数据库表 t_kb_chunk。
 * 每个切片是检索的最小单位：存原文、向量（JSON 字符串）、模型名、维度和元数据。
 */
@Data
public class KbChunk {
    /** 主键，自增 */
    private Long id;
    /** 所属知识库 ID */
    private Long kbId;
    /** 所属文档 ID */
    private Long docId;
    /** 所属租户 ID，租户隔离字段 */
    private Long tenantId;
    /** 切片在文档内的序号，从 0 开始 */
    private Integer chunkIndex;
    /** 切片原文 */
    private String content;
    /** 切片字符数 */
    private Integer charCount;
    /** 向量，存为 JSON 数组字符串，如 "[0.01,-0.02,...]" */
    private String embedding;
    /** 生成该向量的 Embedding 模型名 */
    private String embeddingModel;
    /** 向量维度 */
    private Integer dim;
    /** 元数据 JSON，如 {"docName":"...","fileType":"md","strategy":"recursive"} */
    private String metadata;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 非表字段：关联查询出的文档名称 */
    private String docName;
}
