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

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @GetMapping("/health")
    public Result<Map<String, String>> health() {
        return Result.ok(Map.of("service", "ka-auth", "status", "UP"));
    }

    @PostMapping("/login")
    public Result<AuthResponse> login(@RequestBody LoginRequest req) {
        return Result.ok(authService.login(req));
    }

    @PostMapping("/register")
    public Result<AuthResponse> register(@RequestBody RegisterRequest req) {
        return Result.ok(authService.register(req));
    }

    @GetMapping("/me")
    public Result<UserVO> me() {
        return Result.ok(authService.me());
    }

    @GetMapping("/users")
    public Result<List<UserVO>> users() {
        return Result.ok(authService.listTenantUsers());
    }
}
