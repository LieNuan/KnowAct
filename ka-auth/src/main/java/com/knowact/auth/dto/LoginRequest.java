package com.knowact.auth.dto;

import lombok.Data;

/**
 * 登录接口的请求体，前端 POST /api/auth/login 时传的 JSON 会被反序列化成这个对象。
 * 例如：{"username":"admin","password":"123456"}
 */
@Data
public class LoginRequest {
    /** 登录用户名 */
    private String username;
    /** 登录密码（明文，仅用于和服务端的 BCrypt 哈希比对） */
    private String password;
}
