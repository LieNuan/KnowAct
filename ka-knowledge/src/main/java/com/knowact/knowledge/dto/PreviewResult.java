package com.knowact.knowledge.dto;

import lombok.Data;

import java.util.List;

/**
 * 切片预览结果（POST /api/knowledge/chunk-preview 的返回 data）。
 * 除了片段列表，还附带块数、平均/最大/最小长度，方便调参对比。
 */
@Data
public class PreviewResult {
    /** 实际使用的切片策略 */
    private String strategy;
    /** 实际使用的切片大小 */
    private int chunkSize;
    /** 实际使用的切片重叠 */
    private int chunkOverlap;
    /** 切出的片段总数 */
    private int chunkCount;
    /** 平均每片字符数 */
    private int avgChars;
    /** 最大片段字符数 */
    private int maxChars;
    /** 最小片段字符数 */
    private int minChars;
    /** 所有片段总字符数 */
    private int totalChars;
    /** 片段明细列表 */
    private List<ChunkPreviewItem> chunks;
}
