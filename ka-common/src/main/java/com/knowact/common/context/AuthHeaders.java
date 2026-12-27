package com.knowact.common.context;

/**
 * 网关鉴权后透传给下游服务的请求头名称常量。
 * 流程：网关校验 JWT 成功 -> 把这 4 个请求头写入下游请求 -> 下游 UserContextFilter 读取并恢复用户上下文。
 */
public interface AuthHeaders {
    /** 当前用户 ID */
    String USER_ID = "X-User-Id";
    /** 当前用户所属租户 ID（下游做租户隔离的依据） */
    String TENANT_ID = "X-Tenant-Id";
    /** 当前用户名 */
    String USERNAME = "X-Username";
    /** 当前用户角色：ADMIN / AGENT / USER */
    String ROLE = "X-Role";
}
