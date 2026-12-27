package com.knowact.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 切片预览中的单个片段（PreviewResult.chunks 的元素）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChunkPreviewItem {
    /** 片段序号，从 0 开始 */
    private int index;
    /** 片段文本内容 */
    private String content;
    /** 片段字符数 */
    private int charCount;
}
