package com.knowact.eval.dto;

import lombok.Data;

/**
 * 提交反馈的请求体
 */
@Data
public class FeedbackRequest {
    /** 被反馈的 AI 消息 ID（必填） */
    private Long messageId;
    /** 所属会话 ID（可选，缺省时由 ka-ai 回查补齐） */
    private Long sessionId;
    /** UP 赞 / DOWN 踩 */
    private String type;
    /** 点踩原因分类 */
    private String reason;
    /** 用户补充说明 */
    private String comment;
    /** 用户纠正后的回答（踩 + 纠错标注） */
    private String correctedAnswer;
    /** 可选快照，未提供时由 ka-ai 内部接口补齐 */
    private String question;
    private String answer;
}
