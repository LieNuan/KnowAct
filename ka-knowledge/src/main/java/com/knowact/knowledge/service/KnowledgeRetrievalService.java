package com.knowact.knowledge.service;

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
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 运行时检索：MySQL 读取切片原文做 BM25，Spring AI SimpleVectorStore 做内存向量检索，
 * 最后交给 RetrievalEngine 融合排序。
 * 由 /internal/retrieve 调用（ka-ai 的问答流程和 search_knowledge 工具）。
 */
@Slf4j
@Service
@RequiredArgsConstructor // 为 final 字段生成构造方法，由 Spring 注入
public class KnowledgeRetrievalService {

    private final KnowledgeBaseMapper kbMapper;
    private final KbChunkMapper chunkMapper;
    private final EmbeddingService embeddingService;
    private final SimpleVectorStore vectorStore;

    /**
     * 检索入口。
     *
     * @param tenantId     租户 ID（必填，来自调用方）
     * @param kbIds        限定检索哪些知识库；为空表示租户下全部知识库
     * @param query        查询文本
     * @param topK         返回条数
     * @param mode         hybrid（混合）/ vector（仅向量）/ keyword（仅关键词）
     * @param vectorWeight hybrid 模式下向量得分的权重（0~1）
     * @param minScore     最低得分阈值，低于它的结果会被过滤掉
     */
    public List<RetrievedChunk> retrieve(Long tenantId, List<Long> kbIds, String query, int topK,
                                         String mode, double vectorWeight, double minScore) {
        if (tenantId == null || query == null || query.isBlank()) {
            return List.of();
        }
        // 1. 先查出租户下所有知识库，用来校验 kbIds 是否属于当前租户（防越权）
        List<KnowledgeBase> allKbs = kbMapper.listByTenant(tenantId);
        if (allKbs.isEmpty()) {
            return List.of();
        }
        Map<Long, KnowledgeBase> kbMap = allKbs.stream().collect(Collectors.toMap(KnowledgeBase::getId, Function.identity()));
        // 2. 没传 kbIds 就检索全部；传了就只保留属于当前租户的 id 并去重
        List<Long> ids = (kbIds == null || kbIds.isEmpty())
                ? new ArrayList<>(kbMap.keySet())
                : kbIds.stream().filter(kbMap::containsKey).distinct().toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        // 3. 从 MySQL 读取切片原文与元数据（向量不存 MySQL）
        List<KbChunk> chunks = chunkMapper.listByKbIds(tenantId, ids);
        if (chunks.isEmpty()) {
            return List.of();
        }

        // 4. 通过 SimpleVectorStore 计算每个切片的向量余弦得分
        Map<Long, Double> vectorScores = new HashMap<>();
        boolean keywordOnly = "keyword".equalsIgnoreCase(mode);
        if (!keywordOnly) {
            FilterExpressionBuilder filterBuilder = new FilterExpressionBuilder();
            FilterExpressionBuilder.Op filter = filterBuilder.eq("tenantId", tenantId);
            if (!ids.isEmpty()) {
                filter = filterBuilder.and(filter, filterBuilder.in("kbId", new ArrayList<Object>(ids)));
            }
            SearchRequest request = SearchRequest.builder()
                    .query(query)
                    .topK(Math.max(chunks.size(), 1))
                    .similarityThresholdAll()
                    .filterExpression(filter.build())
                    .build();
            List<Document> hits = vectorStore.similaritySearch(request);
            if (hits != null) {
                for (Document hit : hits) {
                    Long chunkId = toLong(hit.getMetadata().get("chunkId"));
                    if (chunkId != null) {
                        double score = hit.getScore() == null ? 0 : hit.getScore();
                        vectorScores.put(chunkId, Math.max(0, score));
                    }
                }
            }
        }

        // 5. 组装检索引擎语料（向量得分已由 SimpleVectorStore 算好，这里不再需要 float[] 向量）
        List<IndexChunk> corpus = new ArrayList<>(chunks.size());
        for (KbChunk c : chunks) {
            corpus.add(new IndexChunk(c.getId(), c.getDocId(), c.getDocName(), c.getKbId(),
                    c.getChunkIndex() == null ? 0 : c.getChunkIndex(), c.getContent(), null, c.getEmbeddingModel()));
        }
        // 6. BM25 + 向量得分融合排序
        List<RetrievedChunk> results = RetrievalEngine.searchWithVectorScores(
                corpus, vectorScores, query, Math.max(1, topK), mode, vectorWeight);
        // 7. 按最低分阈值过滤
        if (minScore > 0) {
            return results.stream().filter(r -> r.getScore() >= minScore).toList();
        }
        return results;
    }

    private Long toLong(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(String.valueOf(value));
            } catch (Exception ignore) {
                return null;
            }
        }
        return null;
    }
}
