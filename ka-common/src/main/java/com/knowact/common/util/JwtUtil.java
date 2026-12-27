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

    /**
     * 签发 JWT 令牌（ka-auth 登录/注册成功时调用）。
     *
     * @param secret      签名密钥，网关和各服务共用同一个（来自环境变量 KNOWACT_JWT_SECRET）
     * @param expireHours 有效期（小时），默认 168 小时
     * @param userId      用户 ID，写入 payload 的 uid
     * @param tenantId    租户 ID，写入 payload 的 tid
     * @param username    用户名，写入 payload 的 username
     * @param role        角色（ADMIN/AGENT/USER），写入 payload 的 role
     * @return 签名后的 JWT 字符串（Header.Payload.Signature 三段式）
     */
    public static String create(String secret, long expireHours, Long userId, Long tenantId, String username, String role) {
        Date now = new Date();
        return JWT.create()
                // 自定义字段：用户 ID、租户 ID、用户名、角色，后续网关从这些字段还原身份
                .setPayload("uid", userId)
                .setPayload("tid", tenantId)
                .setPayload("username", username)
                .setPayload("role", role)
                // 签发时间
                .setPayload("iat", now)
                // 过期时间 = 当前时间 + expireHours 小时
                .setExpiresAt(DateUtil.offsetHour(now, (int) expireHours))
                // 用密钥对 Header + Payload 做签名，防止 token 被篡改
                .setKey(secret.getBytes(StandardCharsets.UTF_8))
                .sign();
    }

    /**
     * 校验签名与过期时间，成功返回 payload，失败抛出 IllegalArgumentException。
     * 网关的 JwtAuthGlobalFilter 会调用它来验证前端带来的 token。
     */
    public static Map<String, Object> parse(String secret, String token) {
        try {
            // 1. 解析 token 并设置密钥
            JWT jwt = JWTUtil.parseToken(token).setKey(secret.getBytes(StandardCharsets.UTF_8));
            // 2. 验签：如果 payload 被改过或密钥不对，verify() 返回 false
            if (!jwt.verify()) {
                throw new IllegalArgumentException("token 签名无效");
            }
            // 3. 校验 exp 过期时间，过期会抛异常
            JWTValidator.of(jwt).validateDate();
            // 4. 返回 payload（含 uid、tid、username、role 等字段）
            return jwt.getPayloads();
        } catch (Exception e) {
            // 统一转换成一个对外异常，由调用方（网关）转成 401 响应
            throw new IllegalArgumentException("token 无效或已过期");
        }
    }
}
