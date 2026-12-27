package com.knowact.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 一次工具调用的明细快照，随助手消息持久化并写入 SSE done 事件
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ToolInvocation {
    /** 工具 key，如 query_order */
    private String toolKey;
    /** 入参 JSON 文本（超长截断到 500 字符） */
    private String arguments;
    /** 返回结果文本（超长截断到 800 字符） */
    private String result;
    /** 是否执行成功 */
    private boolean success;
    /** 调用耗时（毫秒） */
    private int durationMs;
}
