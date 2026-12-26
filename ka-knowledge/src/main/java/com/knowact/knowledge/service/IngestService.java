package com.knowact.knowledge.service;

import com.knowact.common.exception.BizException;
import com.knowact.common.util.JsonUtil;
import com.knowact.knowledge.chunk.ChunkStrategy;
import com.knowact.knowledge.chunk.TextChunker;
import com.knowact.knowledge.embedding.EmbeddingService;
import com.knowact.knowledge.entity.KbChunk;
import com.knowact.knowledge.entity.KbDocument;
import com.knowact.knowledge.entity.KnowledgeBase;
import com.knowact.knowledge.mapper.KbChunkMapper;
import com.knowact.knowledge.mapper.KbDocumentMapper;
import com.knowact.knowledge.mapper.KnowledgeBaseMapper;
import com.knowact.knowledge.parser.DocumentParser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 文档入库流水线：解析 → 切片 → 向量化 → 落库
 * 文档状态：PENDING → PARSING → CHUNKING → EMBEDDING → DONE / FAILED
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IngestService {

    private final KbDocumentMapper docMapper;
    private final KnowledgeBaseMapper kbMapper;
    private final KbChunkMapper chunkMapper;
    private final DocumentParser documentParser;
    private final EmbeddingService embeddingService;

    @Async("ingestExecutor")
    public void ingestAsync(Long docId) {
        doIngest(docId);
    }

    /** 同步入库（演示数据初始化 / QA 文档沉淀使用） */
    public void ingestNow(Long docId) {
        doIngest(docId);
    }

    private void doIngest(Long docId) {
        KbDocument doc = docMapper.findByIdInternal(docId);
        if (doc == null) {
            return;
        }
        KnowledgeBase kb = kbMapper.findByIdInternal(doc.getKbId());
        if (kb == null) {
            docMapper.updateStatus(docId, "FAILED", "知识库不存在");
            return;
        }
        try {
            // 1. 解析
            docMapper.updateStatus(docId, "PARSING", null);
            String text = doc.getContent();
            if (text == null || text.isBlank()) {
                if (doc.getFilePath() == null || doc.getFilePath().isBlank()) {
                    throw new BizException("文档没有可解析的内容或文件");
                }
                text = documentParser.parse(Path.of(doc.getFilePath()), doc.getFileType());
                if (text == null || text.isBlank()) {
                    throw new BizException("未能从文档中解析出有效文本");
                }
                text = TextChunker.normalize(text);
                docMapper.updateContent(docId, text, text.length());
            }

            // 2. 切片
            docMapper.updateStatus(docId, "CHUNKING", null);
            ChunkStrategy strategy = doc.getStrategy() != null && !doc.getStrategy().isBlank()
                    ? ChunkStrategy.from(doc.getStrategy()) : ChunkStrategy.from(kb.getChunkStrategy());
            int size = clampSize(doc.getChunkSize() != null ? doc.getChunkSize() : kb.getChunkSize());
            int overlap = clampOverlap(doc.getChunkOverlap() != null ? doc.getChunkOverlap() : kb.getChunkOverlap(), size);
            List<String> pieces = TextChunker.chunk(text, strategy, size, overlap);
            if (pieces.isEmpty()) {
                throw new BizException("切片结果为空");
            }

            // 3. 向量化
            docMapper.updateStatus(docId, "EMBEDDING", null);
            String model = kb.getEmbeddingModel();
            if (!embeddingService.exists(model)) {
                throw new BizException("不支持的 Embedding 模型：" + model);
            }
            List<float[]> vectors = embeddingService.embed(model, pieces);

            // 4. 落库（先删旧切片，支持重建索引）
            chunkMapper.deleteByDocId(docId);
            List<KbChunk> chunks = new ArrayList<>(pieces.size());
            for (int i = 0; i < pieces.size(); i++) {
                String content = pieces.get(i);
                KbChunk chunk = new KbChunk();
                chunk.setKbId(doc.getKbId());
                chunk.setDocId(docId);
                chunk.setTenantId(doc.getTenantId());
                chunk.setChunkIndex(i);
                chunk.setContent(content);
                chunk.setCharCount(content.length());
                float[] vec = i < vectors.size() ? vectors.get(i) : new float[0];
                chunk.setEmbedding(JsonUtil.toJson(vec));
                chunk.setEmbeddingModel(model);
                chunk.setDim(vec.length);
                Map<String, Object> meta = new LinkedHashMap<>();
                meta.put("docName", doc.getName());
                meta.put("fileType", doc.getFileType());
                meta.put("strategy", strategy.getCode());
                chunk.setMetadata(JsonUtil.toJson(meta));
                chunks.add(chunk);
            }
            int batch = 20;
            for (int i = 0; i < chunks.size(); i += batch) {
                chunkMapper.batchInsert(chunks.subList(i, Math.min(chunks.size(), i + batch)));
            }
            docMapper.updateResult(docId, "DONE", null, chunks.size());
            kbMapper.updateStats(kb.getId());
            log.info("文档入库完成 docId={} name={} chunks={} model={} strategy={} size={} overlap={}",
                    docId, doc.getName(), chunks.size(), model, strategy.getCode(), size, overlap);
        } catch (Exception e) {
            log.error("文档入库失败 docId={} name={}", docId, doc.getName(), e);
            String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
            docMapper.updateStatus(docId, "FAILED", msg.length() > 480 ? msg.substring(0, 480) : msg);
            kbMapper.updateStats(doc.getKbId());
        }
    }

    public static int clampSize(Integer size) {
        int s = size == null ? 500 : size;
        return Math.max(50, Math.min(4000, s));
    }

    public static int clampOverlap(Integer overlap, int size) {
        int o = overlap == null ? 80 : overlap;
        return Math.max(0, Math.min(o, size - 1));
    }
}
