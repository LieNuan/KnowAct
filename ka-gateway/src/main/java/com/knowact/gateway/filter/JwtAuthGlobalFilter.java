package com.knowact.gateway.filter;

import com.knowact.common.context.AuthHeaders;
import com.knowact.common.result.Result;
import com.knowact.common.util.JsonUtil;
import com.knowact.common.util.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 网关统一鉴权：校验 JWT 后将用户信息写入下游请求头（同时清理客户端伪造的同名请求头）
 */
@Slf4j
@Component
public class JwtAuthGlobalFilter implements GlobalFilter, Ordered {

    private static final List<String> WHITELIST = List.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/health"
    );

    private final AntPathMatcher matcher = new AntPathMatcher();

    @Value("${knowact.jwt.secret}")
    private String secret;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        if (HttpMethod.OPTIONS.equals(request.getMethod()) || WHITELIST.stream().anyMatch(p -> matcher.match(p, path))) {
            return chain.filter(exchange);
        }

        String auth = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (auth == null || !auth.startsWith("Bearer ")) {
            return unauthorized(exchange.getResponse(), "请先登录");
        }
        try {
            Map<String, Object> payload = JwtUtil.parse(secret, auth.substring(7));
            Long userId = ((Number) payload.get("uid")).longValue();
            Long tenantId = ((Number) payload.get("tid")).longValue();
            String username = String.valueOf(payload.get("username"));
            String role = String.valueOf(payload.get("role"));

            ServerHttpRequest mutated = request.mutate().headers(headers -> {
                headers.remove(AuthHeaders.USER_ID);
                headers.remove(AuthHeaders.TENANT_ID);
                headers.remove(AuthHeaders.USERNAME);
                headers.remove(AuthHeaders.ROLE);
                headers.set(AuthHeaders.USER_ID, String.valueOf(userId));
                headers.set(AuthHeaders.TENANT_ID, String.valueOf(tenantId));
                headers.set(AuthHeaders.USERNAME, username);
                headers.set(AuthHeaders.ROLE, role);
            }).build();
            return chain.filter(exchange.mutate().request(mutated).build());
        } catch (Exception e) {
            return unauthorized(exchange.getResponse(), "登录已过期，请重新登录");
        }
    }

    private Mono<Void> unauthorized(ServerHttpResponse response, String message) {
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] bytes = JsonUtil.toJson(Result.fail(401, message)).getBytes(StandardCharsets.UTF_8);
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
