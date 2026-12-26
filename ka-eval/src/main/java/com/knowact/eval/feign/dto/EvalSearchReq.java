package com.knowact.eval.feign.dto;

import lombok.Data;

@Data
public class EvalSearchReq {
    private String indexKey;
    private String query;
    private Integer topK;
    private String mode;
    private Double vectorWeight;
}
