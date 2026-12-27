package com.knowact.common.context;

import com.knowact.common.exception.BizException;

/**
 * 当前登录用户上下文（由 UserContextFilter 从网关头解析写入）
 */
public class UserContext {
    /**
     * ThreadLocal：每个请求线程各自保存一份 AuthUser，互不干扰。
     * 写入方是 UserContextFilter，读取方是各业务的 Service / Controller。
     */
    private static final ThreadLocal<AuthUser> HOLDER = new ThreadLocal<>();

    /** 写入当前线程的用户上下文（由 UserContextFilter 调用） */
    public static void set(AuthUser user) {
        HOLDER.set(user);
    }

    /** 获取当前线程的用户上下文，可能为 null */
    public static AuthUser get() {
        return HOLDER.get();
    }

    /** 清理当前线程的用户上下文（请求结束时由 UserContextFilter 调用，防止内存泄漏/串数据） */
    public static void clear() {
        HOLDER.remove();
    }

    /**
     * 获取必须存在的用户上下文；如果未登录直接抛 401 业务异常。
     * 下面几个快捷方法都基于它。
     */
    public static AuthUser require() {
        AuthUser user = HOLDER.get();
        if (user == null || user.getUserId() == null || user.getTenantId() == null) {
            throw new BizException(401, "未登录或登录已失效");
        }
        return user;
    }

    /** 当前用户 ID（如查询“我的会话”时用） */
    public static Long userId() {
        return require().getUserId();
    }

    /** 当前租户 ID（几乎每个查询都靠它做租户隔离） */
    public static Long tenantId() {
        return require().getTenantId();
    }

    /** 当前用户名 */
    public static String username() {
        return require().getUsername();
    }

    /** 当前用户角色 */
    public static String role() {
        return require().getRole();
    }

    /** 是否管理员（工单分配、审核等操作会用它做权限判断） */
    public static boolean isAdmin() {
        AuthUser u = get();
        return u != null && "ADMIN".equalsIgnoreCase(u.getRole());
    }
}
