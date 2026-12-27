package com.knowact.auth.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 租户实体，对应数据库表 t_tenant。
 * 每个租户是一套独立的数据空间，知识库、会话、工单等都按租户隔离。
 */
@Data
public class Tenant {
    /** 主键，自增 */
    private Long id;
    /** 租户名称，如“星辰科技” */
    private String name;
    /** 租户代码，唯一，如 XC / YF；注册时填写它即可加入已有租户 */
    private String code;
    /** 状态：1 正常 / 0 禁用 */
    private Integer status;
    /** 创建时间 */
    private LocalDateTime createdAt;
}
