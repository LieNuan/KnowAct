package com.knowact.knowledge.dto;

import lombok.Data;

@Data
public class QaDocRequest {
    private Long tenantId;
    private Long kbId;
    private String question;
    private String answer;
    private String title;
}
