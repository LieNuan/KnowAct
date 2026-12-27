package com.knowact.ai.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 会话实体（对应表 t_ai_session）
 * 一次连续对话 = 一条会话记录；首次提问时创建，标题取首条问题的前 36 个字
 */
@Data
public class AiSession {
    private Long id;
    /** 租户 ID，所有查询都带这个条件做数据隔离 */
    private Long tenantId;
    /** 会话归属的用户 ID */
    private Long userId;
    /** 用户名快照，便于后台列表按用户名搜索 */
    private String username;
    /** 会话标题（由首条问题截断生成） */
    private String title;
    /** 会话渠道，目前固定 WEB */
    private String channel;
    /** 消息总数，由 refreshStats 从 t_ai_message 统计后回写 */
    private Integer messageCount;
    /** 最近一条助手回答的置信度，列表展示用 */
    private Double lastConfidence;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
