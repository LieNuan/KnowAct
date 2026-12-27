package com.knowact.ai.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 工具配置实体（对应表 t_ai_tool）
 * 代码里用 @Tool(name=...) 定义工具，这张表用来做「开关 + 白名单」管控：
 * 只有 enabled=1 且 whitelisted=1 的工具才会暴露给大模型
 */
@Data
public class AiTool {
    private Long id;
    /** 工具唯一标识，必须与 @Tool(name=...) 一致，如 query_order */
    private String toolKey;
    /** 后台展示名称 */
    private String displayName;
    /** 工具功能说明（展示用） */
    private String description;
    /** 该工具背后实际调用的微服务名，如 ka-biz / ka-ticket / ka-knowledge */
    private String serviceName;
    /** 参数提示，如 orderNo */
    private String paramsHint;
    /** 是否启用：1 启用 / 0 停用 */
    private Integer enabled;
    /** 是否加入白名单：1 允许暴露给模型 / 0 不允许 */
    private Integer whitelisted;
    private LocalDateTime updatedAt;
}
