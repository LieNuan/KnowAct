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
 * 网关统一鉴权全局过滤器：所有经过网关的请求都会先走这里。
 * 职责：
 * 1. 白名单请求（登录/注册/健康检查、OPTIONS 预检）直接放行；
 * 2. 其他请求校验 Authorization: Bearer <JWT>，无效则返回 HTTP 401；
 * 3. 校验通过后，从 JWT payload 取出用户信息，写入 4 个请求头传给下游服务；
 * 4. 写入前先删掉客户端可能伪造的同名请求头，保证身份信息只能由网关产生。
 */
@Slf4j
@Component
public class JwtAuthGlobalFilter implements GlobalFilter, Ordered {

    /** 白名单：这些路径不需要携带 token */
    private static final List<String> WHITELIST = List.of(
            "/api/auth/login",
            "/api/auth/register",
            "/api/auth/health"
    );

    /** 用于路径通配匹配（支持 /api/** 这类写法） */
    private final AntPathMatcher matcher = new AntPathMatcher();

    /** JWT 签名密钥，来自 Nacos 公共配置，必须与 ka-auth 签发 token 时用的密钥一致 */
    @Value("${knowact.jwt.secret}")
    private String secret;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        // 1. OPTIONS 预检请求，或命中白名单路径，直接放行
        if (HttpMethod.OPTIONS.equals(request.getMethod()) || WHITELIST.stream().anyMatch(p -> matcher.match(p, path))) {
            return chain.filter(exchange);
        }

        // 2. 取请求头 Authorization，格式必须是 "Bearer <token>"
        String auth = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (auth == null || !auth.startsWith("Bearer ")) {
            return unauthorized(exchange.getResponse(), "请先登录");
        }
        try {
            // 3. 去掉 "Bearer " 前缀，验签并解析 payload（失败会抛异常）
            Map<String, Object> payload = JwtUtil.parse(secret, auth.substring(7));
            Long userId = ((Number) payload.get("uid")).longValue();
            Long tenantId = ((Number) payload.get("tid")).longValue();
            String username = String.valueOf(payload.get("username"));
            String role = String.valueOf(payload.get("role"));

            // 4. 改造请求头：先移除客户端伪造的同名头，再由网关写入真实身份信息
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
            // 5. 带着改造后的请求继续往下转发到具体微服务
            return chain.filter(exchange.mutate().request(mutated).build());
        } catch (Exception e) {
            // token 过期、签名不对、格式错误等，统一返回 401
            return unauthorized(exchange.getResponse(), "登录已过期，请重新登录");
        }
    }

    /**
     * 构造 HTTP 401 响应，响应体为统一格式：{"code":401,"message":"...","data":null}
     */
    private Mono<Void> unauthorized(ServerHttpResponse response, String message) {
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] bytes = JsonUtil.toJson(Result.fail(401, message)).getBytes(StandardCharsets.UTF_8);
        DataBuffer buffer = response.bufferFactory().wrap(bytes);
        return response.writeWith(Mono.just(buffer));
    }

    /**
     * 过滤器执行顺序，-100 表示尽量靠前执行（在路由转发之前完成鉴权）。
     */
    @Override
    public int getOrder() {
        return -100;
    }
}
