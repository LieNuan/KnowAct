package com.knowact.knowledge.dto;

import lombok.Data;

@Data
public class EvalSearchRequest {
    private String indexKey;
    private String query;
    private Integer topK;
    private String mode;
    private Double vectorWeight;
}
