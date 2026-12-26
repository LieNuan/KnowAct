package com.knowact.ai.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class AiTool {
    private Long id;
    private String toolKey;
    private String displayName;
    private String description;
    private String serviceName;
    private String paramsHint;
    private Integer enabled;
    private Integer whitelisted;
    private LocalDateTime updatedAt;
}
