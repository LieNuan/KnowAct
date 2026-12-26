package com.knowact.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ToolInvocation {
    private String toolKey;
    private String arguments;
    private String result;
    private boolean success;
    private int durationMs;
}
