package com.knowact.common.context;

import com.knowact.common.exception.BizException;

/**
 * 当前登录用户上下文（由 UserContextFilter 从网关头解析写入）
 */
public class UserContext {
    private static final ThreadLocal<AuthUser> HOLDER = new ThreadLocal<>();

    public static void set(AuthUser user) {
        HOLDER.set(user);
    }

    public static AuthUser get() {
        return HOLDER.get();
    }

    public static void clear() {
        HOLDER.remove();
    }

    public static AuthUser require() {
        AuthUser user = HOLDER.get();
        if (user == null || user.getUserId() == null || user.getTenantId() == null) {
            throw new BizException(401, "未登录或登录已失效");
        }
        return user;
    }

    public static Long userId() {
        return require().getUserId();
    }

    public static Long tenantId() {
        return require().getTenantId();
    }

    public static String username() {
        return require().getUsername();
    }

    public static String role() {
        return require().getRole();
    }

    public static boolean isAdmin() {
        AuthUser u = get();
        return u != null && "ADMIN".equalsIgnoreCase(u.getRole());
    }
}
