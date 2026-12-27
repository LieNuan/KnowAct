package com.knowact.eval.feign.dto;

import lombok.Data;

/**
 * ka-knowledge「可用 Embedding 模型」接口返回的单个模型信息
 */
@Data
public class ModelInfoDTO {
    /** 模型名（如 text-embedding-v3） */
    private String name;
    /** 模型提供方（如 阿里云百炼） */
    private String provider;
    /** 向量维度 */
    private int dim;
    /** 模型说明 */
    private String description;
}
