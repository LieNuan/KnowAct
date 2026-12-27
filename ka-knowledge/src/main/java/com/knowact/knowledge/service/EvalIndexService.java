package com.knowact.knowledge.service;

import com.knowact.common.exception.BizException;
import com.knowact.knowledge.chunk.ChunkStrategy;
import com.knowact.knowledge.chunk.TextChunker;
import com.knowact.knowledge.embedding.EmbeddingService;
import com.knowact.knowledge.entity.KbDocument;
import com.knowact.knowledge.entity.KnowledgeBase;
import com.knowact.knowledge.mapper.KbDocumentMapper;
import com.knowact.knowledge.mapper.KnowledgeBaseMapper;
import com.knowact.knowledge.retrieval.IndexChunk;
import com.knowact.knowledge.retrieval.RetrievalEngine;
import com.knowact.knowledge.retrieval.RetrievedChunk;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 评测用内存索引：用指定「分块策略 / 分块大小 / Embedding 模型」临时重建知识库索引并检索，
 * 便于对比不同策略与模型的效果，不影响线上已入库的切片。
 *
 * 流程：ka-eval 先调 build() 拿到 indexKey，再逐题调 search(indexKey, query) 检索。
 */
@Slf4j
@Service
@RequiredArgsConstructor // 为 final 字段生成构造方法，由 Spring 注入
public class EvalIndexService {

    /** 内存里最多缓存 6 个评测索引，超过按 LRU 淘汰最久未用的 */
    private static final int MAX_CACHED_INDEXES = 6;

    private final KnowledgeBaseMapper kbMapper;
    private final KbDocumentMapper docMapper;
    private final EmbeddingService embeddingService;

    /**
     * 评测索引缓存：key 是 indexKey，value 是内存中的索引对象。
     * LinkedHashMap 构造参数 accessOrder = true 表示按访问顺序排序，
     * 配合重写的 removeEldestEntry 实现「超过 6 个就删掉最老的」的 LRU 策略；
     * Collections.synchronizedMap 保证多线程访问安全。
     */
    private final Map<String, EvalIndex> cache = Collections.synchronizedMap(
            new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, EvalIndex> eldest) {
                    return size() > MAX_CACHED_INDEXES;
                }
            });

    /** 内存索引对象：保存本次评测用的切片（已带向量）和模型信息 */
    public static class EvalIndex {
        String key;
        Long kbId;
        String embeddingModel;
        int dim;
        List<IndexChunk> chunks;
    }

    /**
     * 构建评测索引：读取知识库下全部文档的全文 content，
     * 按指定策略重新切片、按指定模型重新向量化，全部放在内存里，不写数据库。
     *
     * @return {"indexKey","chunkCount","dim","embeddingModel","chunkStrategy","chunkSize","chunkOverlap"}
     */
    public Map<String, Object> build(Long kbId, Long tenantId, String embeddingModel, String strategy,
                                     Integer chunkSize, Integer chunkOverlap) {
        if (kbId == null || tenantId == null) {
            throw new BizException("kbId 与 tenantId 不能为空");
        }
        KnowledgeBase kb = kbMapper.findById(kbId, tenantId);
        if (kb == null) {
            throw new BizException("知识库不存在");
        }
        if (!embeddingService.exists(embeddingModel)) {
            throw new BizException("不支持的 Embedding 模型：" + embeddingModel);
        }
        ChunkStrategy cs = ChunkStrategy.from(strategy);
        int size = IngestService.clampSize(chunkSize);
        int overlap = IngestService.clampOverlap(chunkOverlap, size);

        // 1. 取知识库下全部文档（含 content 全文）
        List<KbDocument> docs = docMapper.listForIndex(kbId, tenantId);
        List<IndexChunk> chunks = new ArrayList<>();
        List<String> texts = new ArrayList<>();
        for (KbDocument doc : docs) {
            if (doc.getContent() == null || doc.getContent().isBlank()) {
                continue;
            }
            // 2. 按评测指定策略重新切片（和线上已入库的切片无关）
            List<String> parts = TextChunker.chunk(doc.getContent(), cs, size, overlap);
            for (int i = 0; i < parts.size(); i++) {
                chunks.add(new IndexChunk(null, doc.getId(), doc.getName(), kbId, i, parts.get(i), null, embeddingModel));
                texts.add(parts.get(i));
            }
        }
        if (chunks.isEmpty()) {
            throw new BizException("知识库没有可用于评测的文档内容，请先上传并解析文档");
        }
        // 3. 按评测指定的 Embedding 模型重新向量化
        List<float[]> vectors = embeddingService.embed(embeddingModel, texts);
        for (int i = 0; i < chunks.size(); i++) {
            chunks.get(i).setVector(vectors.get(i));
        }
        int dim = vectors.get(0).length;

        // 4. 生成 12 位随机 indexKey，把索引放进缓存
        EvalIndex index = new EvalIndex();
        index.key = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        index.kbId = kbId;
        index.embeddingModel = embeddingModel;
        index.dim = dim;
        index.chunks = chunks;
        cache.put(index.key, index);
        log.info("评测索引构建完成 key={} kbId={} model={} strategy={} size={} overlap={} chunks={} dim={}",
                index.key, kbId, embeddingModel, cs.getCode(), size, overlap, chunks.size(), dim);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("indexKey", index.key);
        result.put("chunkCount", chunks.size());
        result.put("dim", dim);
        result.put("embeddingModel", embeddingModel);
        result.put("chunkStrategy", cs.getCode());
        result.put("chunkSize", size);
        result.put("chunkOverlap", overlap);
        return result;
    }

    /**
     * 在指定的评测索引上检索单条问题。
     * 如果索引已被 LRU 淘汰（或服务重启），提示重新发起评测。
     */
    public List<RetrievedChunk> search(String indexKey, String query, Integer topK, String mode, Double vectorWeight) {
        EvalIndex index = cache.get(indexKey);
        if (index == null) {
            throw new BizException("评测索引不存在或已过期，请重新发起评测");
        }
        if (query == null || query.isBlank()) {
            return List.of();
        }
        // 用索引对应的模型把查询也向量化，再走同一个检索打分逻辑
        float[] qv = embeddingService.embed(index.embeddingModel, List.of(query)).get(0);
        return RetrievalEngine.search(index.chunks, Map.of(index.embeddingModel, qv), query,
                topK == null ? 5 : Math.max(1, topK), mode == null ? "hybrid" : mode,
                vectorWeight == null ? 0.6 : vectorWeight);
    }
}
