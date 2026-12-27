package com.knowact.eval.feign.dto;

import lombok.Data;

/**
 * ka-ai「消息上下文」接口返回的数据：一条 AI 回答对应的提问、答案及置信度等
 */
@Data
public class MessageContextDTO {
    /** 消息 ID */
    private Long messageId;
    /** 所属会话 ID */
    private Long sessionId;
    /** 提问用户 ID */
    private Long userId;
    /** 用户问题 */
    private String question;
    /** AI 回答 */
    private String answer;
    /** 回答置信度 */
    private Double confidence;
    /** 是否需要转人工 */
    private boolean needHuman;
    /** 关联的工单编号（转人工时生成） */
    private String ticketNo;
}
