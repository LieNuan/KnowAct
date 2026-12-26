package com.knowact.auth.dto;

import lombok.Data;

@Data
public class UserVO {
    private Long id;
    private String username;
    private String nickname;
    private String role;
    private Long tenantId;
    private String tenantName;
}
