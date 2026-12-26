package com.knowact.ai.dto;

import lombok.Data;

import java.util.List;

@Data
public class ChatRequest {
    /** 为空则新建会话 */
    private Long sessionId;
    private String message;
    /** 为空则检索租户下全部知识库 */
    private List<Long> kbIds;
    /** 是否启用 Function Calling 工具，默认 true */
    private Boolean useTools;
}
