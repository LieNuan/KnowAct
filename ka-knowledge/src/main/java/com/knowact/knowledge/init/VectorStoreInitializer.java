package com.knowact.knowledge.init;

import com.knowact.knowledge.entity.KbChunk;
import com.knowact.knowledge.mapper.KbChunkMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 启动时从 MySQL 已有切片重建 SimpleVectorStore 内存向量库。
 * SimpleVectorStore 是进程内内存存储，重启会清空，所以每次启动都重新向量化一遍；
 * 在 DemoDataInitializer 之前执行，避免重复加载示例文档。
 */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class VectorStoreInitializer implements ApplicationRunner {

    private final KbChunkMapper chunkMapper;
    private final SimpleVectorStore vectorStore;

    @Override
    public void run(ApplicationArguments args) {
        try {
            List<KbChunk> chunks = chunkMapper.listAllForVectorStore();
            if (chunks.isEmpty()) {
                return;
            }
            List<Document> docs = new ArrayList<>(chunks.size());
            for (KbChunk c : chunks) {
                if (c.getContent() == null || c.getContent().isBlank()) {
                    continue;
                }
                Map<String, Object> meta = new LinkedHashMap<>();
                meta.put("chunkId", c.getId());
                meta.put("kbId", c.getKbId());
                meta.put("docId", c.getDocId());
                meta.put("tenantId", c.getTenantId());
                meta.put("chunkIndex", c.getChunkIndex());
                meta.put("docName", c.getDocName());
                meta.put("embeddingModel", c.getEmbeddingModel());
                meta.put("dim", c.getDim() == null ? 0 : c.getDim());
                docs.add(Document.builder()
                        .id(String.valueOf(c.getId()))
                        .text(c.getContent())
                        .metadata(meta)
                        .build());
            }
            if (!docs.isEmpty()) {
                vectorStore.add(docs);
                log.info("SimpleVectorStore 内存向量库重建完成 chunks={}", docs.size());
            }
        } catch (Exception e) {
            log.error("SimpleVectorStore 内存向量库重建失败：{}", e.getMessage());
        }
    }
}
