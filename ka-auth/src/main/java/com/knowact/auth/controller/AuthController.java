package com.knowact.auth.controller;

import com.knowact.auth.dto.AuthResponse;
import com.knowact.auth.dto.LoginRequest;
import com.knowact.auth.dto.RegisterRequest;
import com.knowact.auth.dto.UserVO;
import com.knowact.auth.service.AuthService;
import com.knowact.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 认证服务对外接口（统一前缀 /api/auth）
 * 网关会把 /api/auth/** 的请求路由到这里；其中 login、register、health 在网关白名单中，无需携带 token。
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor // Lombok 自动生成构造方法，Spring 通过构造方法注入 authService
public class AuthController {

    private final AuthService authService;

    /**
     * 健康检查接口（网关白名单，无需登录）
     * 返回固定 JSON：{"service":"ka-auth","status":"UP"}
     */
    @GetMapping("/health")
    public Result<Map<String, String>> health() {
        return Result.ok(Map.of("service", "ka-auth", "status", "UP"));
    }

    /**
     * 登录接口（网关白名单，无需登录）
     * 请求体：{"username":"admin","password":"123456"}
     * 返回：{ token: "JWT 字符串", user: 用户信息 }
     */
    @PostMapping("/login")
    public Result<AuthResponse> login(@RequestBody LoginRequest req) {
        return Result.ok(authService.login(req));
    }

    /**
     * 注册接口（网关白名单，无需登录）
     * tenantCode 填已有租户代码（如 XC / YF）则加入该租户；
     * tenantCode 留空则自动创建新租户，注册人成为该租户的 ADMIN。
     */
    @PostMapping("/register")
    public Result<AuthResponse> register(@RequestBody RegisterRequest req) {
        return Result.ok(authService.register(req));
    }

    /**
     * 查询当前登录用户信息
     * 需要登录：网关校验 JWT 后会把 X-User-Id / X-Tenant-Id 等请求头透传给本服务，
     * 本方法里通过 UserContext 取到当前用户 ID。
     */
    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.ok(authService.me());
    }

    /**
     * 查询当前租户下的全部成员（用于工单分配时选择客服）
     * 需要登录：租户 ID 同样来自网关透传的 X-Tenant-Id 请求头。
     */
    @GetMapping("/users")
    public Result<List<UserVO>> users() {
        return Result.ok(authService.listTenantUsers());
    }
}
