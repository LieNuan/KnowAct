package com.knowact.common.context;

/**
 * 网关鉴权后透传给下游服务的请求头
 */
public interface AuthHeaders {
    String USER_ID = "X-User-Id";
    String TENANT_ID = "X-Tenant-Id";
    String USERNAME = "X-Username";
    String ROLE = "X-Role";
}
