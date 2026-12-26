package com.knowact.knowledge.dto;

import lombok.Data;

import java.util.List;

@Data
public class RetrieveRequest {
    private Long tenantId;
    private List<Long> kbIds;
    private String query;
    private Integer topK;
    private String mode;
    private Double vectorWeight;
    private Double minScore;
}
