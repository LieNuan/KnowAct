package com.knowact.knowledge.service;

import com.knowact.common.util.JsonUtil;
import com.knowact.knowledge.embedding.EmbeddingService;
import com.knowact.knowledge.entity.KbChunk;
import com.knowact.knowledge.entity.KnowledgeBase;
import com.knowact.knowledge.mapper.KbChunkMapper;
import com.knowact.knowledge.mapper.KnowledgeBaseMapper;
import com.knowact.knowledge.retrieval.IndexChunk;
import com.knowact.knowledge.retrieval.RetrievalEngine;
import com.knowact.knowledge.retrieval.RetrievedChunk;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 运行时检索：读取 t_kb_chunk 中的已存切片做「向量 + 关键词」混合检索
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class KnowledgeRetrievalService {

    private final KnowledgeBaseMapper kbMapper;
    private final KbChunkMapper chunkMapper;
    private final EmbeddingService embeddingService;

    public List<RetrievedChunk> retrieve(Long tenantId, List<Long> kbIds, String query, int topK,
                                         String mode, double vectorWeight, double minScore) {
        if (tenantId == null || query == null || query.isBlank()) {
            return List.of();
        }
        List<KnowledgeBase> allKbs = kbMapper.listByTenant(tenantId);
        if (allKbs.isEmpty()) {
            return List.of();
        }
        Map<Long, KnowledgeBase> kbMap = allKbs.stream().collect(Collectors.toMap(KnowledgeBase::getId, Function.identity()));
        List<Long> ids = (kbIds == null || kbIds.isEmpty())
                ? new ArrayList<>(kbMap.keySet())
                : kbIds.stream().filter(kbMap::containsKey).distinct().toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        List<KbChunk> chunks = chunkMapper.listByKbIds(tenantId, ids);
        if (chunks.isEmpty()) {
            return List.of();
        }

        Map<String, float[]> queryVectors = new HashMap<>();
        List<IndexChunk> corpus = new ArrayList<>(chunks.size());
        for (KbChunk c : chunks) {
            String model = c.getEmbeddingModel();
            float[] vec = null;
            if (c.getEmbedding() != null && !c.getEmbedding().isBlank()) {
                try {
                    vec = JsonUtil.parse(c.getEmbedding(), float[].class);
                } catch (Exception ignore) {
                    vec = null;
                }
            }
            if (vec != null && model != null && embeddingService.exists(model) && !queryVectors.containsKey(model)) {
                queryVectors.put(model, embeddingService.embed(model, List.of(query)).get(0));
            }
            float[] qv = model == null ? null : queryVectors.get(model);
            if (vec != null && (qv == null || qv.length != vec.length)) {
                vec = null;
            }
            corpus.add(new IndexChunk(c.getId(), c.getDocId(), c.getDocName(), c.getKbId(),
                    c.getChunkIndex() == null ? 0 : c.getChunkIndex(), c.getContent(), vec, model));
        }
        List<RetrievedChunk> results = RetrievalEngine.search(corpus, queryVectors, query, Math.max(1, topK), mode, vectorWeight);
        if (minScore > 0) {
            return results.stream().filter(r -> r.getScore() >= minScore).toList();
        }
        return results;
    }
}
