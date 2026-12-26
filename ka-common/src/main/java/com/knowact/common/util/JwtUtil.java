package com.knowact.common.util;

import cn.hutool.core.date.DateUtil;
import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTUtil;
import cn.hutool.jwt.JWTValidator;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

/**
 * 基于 Hutool JWT 的轻量令牌工具。
 * payload: uid(用户ID)、tid(租户ID)、username、role
 */
public class JwtUtil {

    public static String create(String secret, long expireHours, Long userId, Long tenantId, String username, String role) {
        Date now = new Date();
        return JWT.create()
                .setPayload("uid", userId)
                .setPayload("tid", tenantId)
                .setPayload("username", username)
                .setPayload("role", role)
                .setPayload("iat", now)
                .setExpiresAt(DateUtil.offsetHour(now, (int) expireHours))
                .setKey(secret.getBytes(StandardCharsets.UTF_8))
                .sign();
    }

    /**
     * 校验签名与过期时间，成功返回 payload，失败抛出 IllegalArgumentException
     */
    public static Map<String, Object> parse(String secret, String token) {
        try {
            JWT jwt = JWTUtil.parseToken(token).setKey(secret.getBytes(StandardCharsets.UTF_8));
            if (!jwt.verify()) {
                throw new IllegalArgumentException("token 签名无效");
            }
            JWTValidator.of(jwt).validateDate();
            return jwt.getPayloads();
        } catch (Exception e) {
            throw new IllegalArgumentException("token 无效或已过期");
        }
    }
}
