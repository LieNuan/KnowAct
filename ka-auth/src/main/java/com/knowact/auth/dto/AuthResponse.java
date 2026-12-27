package com.knowact.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录/注册成功后的响应体。
 * 前端拿到 token 后存到 localStorage，之后每次请求都在请求头带 Authorization: Bearer <token>。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthResponse {
    /** JWT 令牌，包含用户 ID、租户 ID、用户名、角色和过期时间 */
    private String token;
    /** 当前登录用户信息（不含密码） */
    private UserVO user;
}
