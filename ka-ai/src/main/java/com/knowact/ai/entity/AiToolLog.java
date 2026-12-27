package com.knowact.ai.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 工具调用日志实体（对应表 t_ai_tool_log）
 * 每次模型调用工具都会落一条记录，用于后台审计、统计和排障
 */
@Data
public class AiToolLog {
    private Long id;
    private Long tenantId;
    /** 触发本次调用的会话 ID */
    private Long sessionId;
    /** 调用的工具 key */
    private String toolKey;
    /** 调用入参 JSON（超长截断到 950 字符） */
    private String arguments;
    /** 工具返回结果文本（超长截断到 4000 字符） */
    private String result;
    /** 是否成功：1 成功 / 0 失败 */
    private Integer success;
    /** 调用耗时（毫秒） */
    private Integer durationMs;
    private LocalDateTime createdAt;
}
