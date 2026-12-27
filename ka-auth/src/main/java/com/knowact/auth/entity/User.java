package com.knowact.auth.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户实体，对应数据库表 t_user。
 * @Data 是 Lombok 注解，会自动生成 getter/setter/toString/equals/hashCode。
 * 字段名与表的下划线列名通过 MyBatis 的“下划线转驼峰”配置自动映射（tenant_id -> tenantId）。
 */
@Data
public class User {
    /** 主键，自增 */
    private Long id;
    /** 所属租户 ID，对应 t_user.tenant_id */
    private Long tenantId;
    /** 登录用户名，全局唯一 */
    private String username;
    /** 密码的 BCrypt 哈希值，不是明文 */
    private String password;
    /** 昵称，展示用 */
    private String nickname;
    /** 角色：ADMIN 管理员 / AGENT 客服 / USER 普通用户 */
    private String role;
    /** 状态：1 正常 / 0 禁用 */
    private Integer status;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
