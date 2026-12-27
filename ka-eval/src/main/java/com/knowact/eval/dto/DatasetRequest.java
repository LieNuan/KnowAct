package com.knowact.eval.dto;

import lombok.Data;

/**
 * 新建评测集的请求体
 */
@Data
public class DatasetRequest {
    /** 关联的知识库 ID（必填） */
    private Long kbId;
    /** 评测集名称（必填） */
    private String name;
    /** 评测集说明 */
    private String description;
}
