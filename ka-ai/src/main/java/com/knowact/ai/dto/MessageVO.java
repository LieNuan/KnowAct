package com.knowact.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 消息展示对象：把数据库里存的 JSON 字符串（citations/toolCalls）解析成对象列表再返回前端
 */
@Data
public class MessageVO {
    private Long id;
    private Long sessionId;
    /** 角色：USER / ASSISTANT */
    private String role;
    private String content;
    /** 引用溯源片段列表（已从 JSON 解析） */
    private List<Citation> citations;
    /** 工具调用明细列表（已从 JSON 解析） */
    private List<ToolInvocation> toolCalls;
    /** 回答置信度 */
    private Double confidence;
    /** 是否转人工 */
    private boolean needHuman;
    private Long ticketId;
    private String ticketNo;
    private Integer latencyMs;
    private LocalDateTime createdAt;
}
