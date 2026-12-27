package com.knowact.auth.dto;

import lombok.Data;

/**
 * 返回给前端的用户视图对象（VO = View Object），只包含可展示字段，不包含密码。
 */
@Data
public class UserVO {
    /** 用户 ID */
    private Long id;
    /** 登录用户名 */
    private String username;
    /** 昵称 */
    private String nickname;
    /** 角色：ADMIN / AGENT / USER */
    private String role;
    /** 所属租户 ID */
    private Long tenantId;
    /** 所属租户名称，如“星辰科技” */
    private String tenantName;
}
