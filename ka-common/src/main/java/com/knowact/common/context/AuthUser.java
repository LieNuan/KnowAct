package com.knowact.common.context;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 当前登录用户的精简信息，由网关透传的请求头解析而来，存放在 UserContext 的 ThreadLocal 中。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthUser {
    /** 用户 ID，对应请求头 X-User-Id */
    private Long userId;
    /** 租户 ID，对应请求头 X-Tenant-Id */
    private Long tenantId;
    /** 用户名，对应请求头 X-Username */
    private String username;
    /** 角色，对应请求头 X-Role */
    private String role;
}
