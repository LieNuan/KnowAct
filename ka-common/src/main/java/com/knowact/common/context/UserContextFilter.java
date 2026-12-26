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
@Component
public class UserContextFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String userId = request.getHeader(AuthHeaders.USER_ID);
        String tenantId = request.getHeader(AuthHeaders.TENANT_ID);
        try {
            if (userId != null && tenantId != null) {
                UserContext.set(new AuthUser(
                        Long.valueOf(userId),
                        Long.valueOf(tenantId),
                        request.getHeader(AuthHeaders.USERNAME),
                        request.getHeader(AuthHeaders.ROLE)));
            }
            chain.doFilter(request, response);
        } finally {
            UserContext.clear();
        }
    }
}
