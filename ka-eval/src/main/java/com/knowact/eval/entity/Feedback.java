package com.knowact.eval.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户反馈实体（表 t_feedback）：对某条 AI 回答的赞/踩及纠错内容
 */
@Data
public class Feedback {
    /** 主键 ID */
    private Long id;
    /** 所属租户 ID */
    private Long tenantId;
    /** 被反馈的 AI 消息 ID（t_ai_message 主键） */
    private Long messageId;
    /** 所属会话 ID */
    private Long sessionId;
    /** 反馈用户 ID */
    private Long userId;
    /** 反馈用户名（冗余存储便于展示） */
    private String username;
    /** 反馈类型：UP 赞 / DOWN 踩 */
    private String type;
    /** 点踩原因分类 */
    private String reason;
    /** 用户补充说明 */
    private String comment;
    /** 用户纠正后的回答 */
    private String correctedAnswer;
    /** 当时用户提问的快照 */
    private String question;
    /** 当时 AI 回答的快照 */
    private String answer;
    /** 处理状态：NEW 新反馈 / PROMOTED 已沉淀 / IGNORED 已忽略 */
    private String status;
    /** 创建时间 */
    private LocalDateTime createdAt;
    /** 更新时间 */
    private LocalDateTime updatedAt;
}
