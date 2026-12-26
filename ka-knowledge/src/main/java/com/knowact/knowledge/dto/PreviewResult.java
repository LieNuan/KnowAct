package com.knowact.knowledge.dto;

import lombok.Data;

import java.util.List;

@Data
public class PreviewResult {
    private String strategy;
    private int chunkSize;
    private int chunkOverlap;
    private int chunkCount;
    private int avgChars;
    private int maxChars;
    private int minChars;
    private int totalChars;
    private List<ChunkPreviewItem> chunks;
}
