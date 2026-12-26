package com.knowact.eval.dto;

import lombok.Data;

@Data
public class PendingQaUpdateRequest {
    private String question;
    private String answer;
    private Long kbId;
}
