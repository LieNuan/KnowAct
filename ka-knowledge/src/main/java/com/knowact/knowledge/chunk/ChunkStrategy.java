package com.knowact.knowledge.chunk;

import com.knowact.common.exception.BizException;

/**
 * 分块策略枚举：code 存数据库/接口传输，label 给前端展示。
 * 默认策略是 recursive（递归分隔符），效果比较均衡。
 */
public enum ChunkStrategy {
    /** 固定长度滑动窗口，按字符数硬切，带重叠 */
    FIXED("fixed", "固定长度分段"),
    /** 按中文/英文句末标点和换行分句，再合并到大小上限 */
    SENTENCE("sentence", "按句分段"),
    /** 递归分隔符：\n\n → \n → 。 → ！ → ？ → ... 逐级细分，默认策略 */
    RECURSIVE("recursive", "递归分隔符"),
    /** QA 问答对：按空行分块，用于反馈沉淀的 QA 文档 */
    QA("qa", "QA 问答对（按空行分块）");

    /** 策略代码，如 "recursive" */
    private final String code;
    /** 中文名称 */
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

    /** 把字符串（忽略大小写、去空格）转成枚举；为空默认 RECURSIVE，非法值抛业务异常 */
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
