package com.knowact.eval.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class EvalDataset {
    private Long id;
    private Long tenantId;
    private Long kbId;
    private String name;
    private String description;
    private LocalDateTime createdAt;
}
