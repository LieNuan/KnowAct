package com.knowact.ai.dto;

import lombok.Data;

/**
 * 后台修改工具开关的请求体，两个字段都可选，不传则保留原值
 */
@Data
public class ToolUpdateRequest {
    /** 是否启用：1 启用 / 0 停用 */
    private Integer enabled;
    /** 是否加入白名单：1 允许暴露给模型 / 0 不允许 */
    private Integer whitelisted;
}
