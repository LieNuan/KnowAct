package com.knowact.auth.dto;

import lombok.Data;

/**
 * 注册接口的请求体，前端 POST /api/auth/register 时传的 JSON 会被反序列化成这个对象。
 * 示例：{"username":"tom","password":"123456","nickname":"汤姆","tenantCode":"XC","tenantName":""}
 */
@Data
public class RegisterRequest {
    /** 用户名，至少 3 个字符，全局唯一 */
    private String username;
    /** 密码，至少 6 位，入库前会用 BCrypt 加密 */
    private String password;
    /** 昵称，可选，不填默认用用户名 */
    private String nickname;
    /** 可选：填写则加入已有租户（代码如 XC / YF），不填则自动创建新租户 */
    private String tenantCode;
    /** 可选：新建租户名称，仅在 tenantCode 留空时生效 */
    private String tenantName;
}
