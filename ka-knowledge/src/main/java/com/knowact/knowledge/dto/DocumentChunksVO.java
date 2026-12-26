package com.knowact.knowledge.dto;

import com.knowact.knowledge.entity.KbChunk;
import com.knowact.knowledge.entity.KbDocument;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DocumentChunksVO {
    private KbDocument doc;
    private List<KbChunk> chunks;
}
