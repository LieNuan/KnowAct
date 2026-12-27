package com.knowact.common.context;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 从网关透传的请求头中恢复用户上下文
 */
/**
 * 用户上下文过滤器：每个 HTTP 请求进入业务 Controller 之前执行一次。
 * 作用是把网关透传的请求头（X-User-Id 等）还原成 AuthUser 放进 ThreadLocal，
 * 这样任意业务代码都能用 UserContext.userId() / tenantId() 取到当前登录用户。
 * 注意：这个过滤器在所有业务服务中都会生效，因为都依赖了 ka-common 且扫描了 com.knowact 包。
 */
@Component
public class UserContextFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // 1. 从请求头读取网关写入的用户 ID 和租户 ID
        String userId = request.getHeader(AuthHeaders.USER_ID);
        String tenantId = request.getHeader(AuthHeaders.TENANT_ID);
        try {
            // 2. 两个头都存在，说明是已登录请求，构造 AuthUser 放进当前线程的 ThreadLocal
            if (userId != null && tenantId != null) {
                UserContext.set(new AuthUser(
                        Long.valueOf(userId),
                        Long.valueOf(tenantId),
                        request.getHeader(AuthHeaders.USERNAME),
                        request.getHeader(AuthHeaders.ROLE)));
            }
            // 3. 继续执行后续的 Filter 和 Controller
            chain.doFilter(request, response);
        } finally {
            // 4. 请求结束后必须清理 ThreadLocal，避免线程复用导致上一位用户的信息串到下个请求
            UserContext.clear();
        }
    }
}
