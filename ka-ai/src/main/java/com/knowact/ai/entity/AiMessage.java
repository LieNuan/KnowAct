package com.knowact.ai.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 消息实体（对应表 t_ai_message）
 * 会话里每一句提问（USER）和每一句回答（ASSISTANT）都存一行；
 * 回答行额外保存引用溯源、工具调用、置信度、是否转人工、关联工单等诊断信息
 */
@Data
public class AiMessage {
    private Long id;
    /** 所属会话 ID */
    private Long sessionId;
    private Long tenantId;
    private Long userId;
    /** 角色：USER 用户提问 / ASSISTANT 助手回答 */
    private String role;
    /** 消息正文 */
    private String content;
    /** 引用溯源列表的 JSON 字符串（仅 ASSISTANT 有），反序列化为 List<Citation> */
    private String citations;
    /** 工具调用明细的 JSON 字符串（仅 ASSISTANT 有），反序列化为 List<ToolInvocation> */
    private String toolCalls;
    /** 回答置信度 0~1（仅 ASSISTANT 有） */
    private Double confidence;
    /** 是否建议/已转人工：1 是 / 0 否 */
    private Integer needHuman;
    /** 关联的人工工单 ID（低置信兜底或用户点击转人工时写入） */
    private Long ticketId;
    /** 关联工单号快照，方便直接展示 */
    private String ticketNo;
    /** 本次回答耗时（毫秒），用于监控 */
    private Integer latencyMs;
    private LocalDateTime createdAt;
}
