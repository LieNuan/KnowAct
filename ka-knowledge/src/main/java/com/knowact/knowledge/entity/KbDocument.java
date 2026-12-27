package com.knowact.knowledge.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档实体，对应数据库表 t_kb_document。
 * 一篇文档从上传到可检索会经历状态流转：PENDING → PARSING → CHUNKING → EMBEDDING → DONE / FAILED。
 */
@Data
public class KbDocument {
    /** 主键，自增 */
    private Long id;
    /** 所属知识库 ID */
    private Long kbId;
    /** 所属租户 ID，租户隔离字段 */
    private Long tenantId;
    /** 文档名称（上传时的原始文件名，或文本文档自定义的名称） */
    private String name;
    /** 文件类型：pdf / docx / md / txt / qa（qa 为反馈沉淀生成的问答文档） */
    private String fileType;
    /** 上传文件在磁盘上的保存路径（文本新建或 QA 文档为空） */
    private String filePath;
    /** 文件大小（字节） */
    private Long fileSize;
    /** 解析出的全文文本（列表查询不返回该字段，单独按 id 查询时才取） */
    private String content;
    /** 文档级切片策略覆盖，为空则用知识库默认策略 */
    private String strategy;
    /** 文档级切片大小覆盖，为空则用知识库默认值 */
    private Integer chunkSize;
    /** 文档级切片重叠覆盖，为空则用知识库默认值 */
    private Integer chunkOverlap;
    /** 处理状态：PENDING / PARSING / CHUNKING / EMBEDDING / DONE / FAILED */
    private String status;
    /** 失败原因（status=FAILED 时填写） */
    private String errorMsg;
    /** 解析出的字符数 */
    private Integer charCount;
    /** 切片数量（入库完成后写入） */
    private Integer chunkCount;
    /** 上传人用户 ID */
    private Long createdBy;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}
