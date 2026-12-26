package com.knowact.eval.feign.dto;

import lombok.Data;

@Data
public class QaDocReq {
    private Long tenantId;
    private Long kbId;
    private String question;
    private String answer;
    private String title;
}
