package com.knowact.ai.dto;

import lombok.Data;

/**
 * 供 ka-eval 反馈沉淀时查询某条助手消息对应的用户问题与回答
 */
@Data
public class MessageContextVO {
    private Long messageId;
    private Long sessionId;
    private Long userId;
    private String question;
    private String answer;
    private Double confidence;
    private boolean needHuman;
    private String ticketNo;
}
