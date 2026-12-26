package com.knowact.auth.dto;

import lombok.Data;

@Data
public class RegisterRequest {
    private String username;
    private String password;
    private String nickname;
    /** 可选：填写则加入已有租户（代码如 XC / YF），不填则自动创建新租户 */
    private String tenantCode;
    /** 可选：新建租户名称 */
    private String tenantName;
}
