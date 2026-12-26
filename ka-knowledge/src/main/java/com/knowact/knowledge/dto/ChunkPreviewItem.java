package com.knowact.knowledge.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChunkPreviewItem {
    private int index;
    private String content;
    private int charCount;
}
