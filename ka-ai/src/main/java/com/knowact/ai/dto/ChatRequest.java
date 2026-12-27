package com.knowact.ai.dto;

import lombok.Data;

import java.util.List;

/**
 * 流式问答请求体（POST /api/ai/chat/stream）
 */
@Data
public class ChatRequest {
    /** 会话 ID：为空则新建会话；续聊时传上一次返回的 sessionId */
    private Long sessionId;
    /** 用户问题，必填，长度不超过 2000 字 */
    private String message;
    /** 参与检索的知识库 ID 列表：为空则检索租户下全部知识库 */
    private List<Long> kbIds;
    /** 是否启用 Function Calling 工具，默认 true */
    private Boolean useTools;
}
