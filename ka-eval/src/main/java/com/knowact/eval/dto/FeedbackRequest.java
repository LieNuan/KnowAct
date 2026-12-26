package com.knowact.eval.dto;

import lombok.Data;

@Data
public class FeedbackRequest {
    private Long messageId;
    private Long sessionId;
    /** UP 赞 / DOWN 踩 */
    private String type;
    private String reason;
    private String comment;
    /** 用户纠正后的回答（踩 + 纠错标注） */
    private String correctedAnswer;
    /** 可选快照，未提供时由 ka-ai 内部接口补齐 */
    private String question;
    private String answer;
}
