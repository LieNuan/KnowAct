package com.knowact.ai.dto;

import lombok.Data;

@Data
public class ToolUpdateRequest {
    private Integer enabled;
    private Integer whitelisted;
}
