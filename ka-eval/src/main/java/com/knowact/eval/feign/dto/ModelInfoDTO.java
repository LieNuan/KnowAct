package com.knowact.eval.feign.dto;

import lombok.Data;

@Data
public class ModelInfoDTO {
    private String name;
    private String provider;
    private int dim;
    private String description;
}
