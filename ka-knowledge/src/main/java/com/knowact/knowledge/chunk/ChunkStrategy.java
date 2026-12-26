package com.knowact.knowledge.chunk;

import com.knowact.common.exception.BizException;

/**
 * 分块策略
 */
public enum ChunkStrategy {
    FIXED("fixed", "固定长度分段"),
    SENTENCE("sentence", "按句分段"),
    RECURSIVE("recursive", "递归分隔符"),
    QA("qa", "QA 问答对（按空行分块）");

    private final String code;
    private final String label;

    ChunkStrategy(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static ChunkStrategy from(String value) {
        if (value == null || value.isBlank()) {
            return RECURSIVE;
        }
        for (ChunkStrategy s : values()) {
            if (s.code.equalsIgnoreCase(value.trim())) {
                return s;
            }
        }
        throw new BizException("不支持的分块策略：" + value);
    }
}
