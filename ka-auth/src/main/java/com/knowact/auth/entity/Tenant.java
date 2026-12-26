package com.knowact.auth.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class Tenant {
    private Long id;
    private String name;
    private String code;
    private Integer status;
    private LocalDateTime createdAt;
}
