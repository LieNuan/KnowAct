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
 * 运行时检索：读取 t_kb_chunk 中的已存切片做「向量 + 关键词」混合检索。
 * 由 /internal/retrieve 调用（ka-ai 的问答流程和 search_knowledge 工具）。
 */
@Slf4j
@Service
@RequiredArgsConstructor // 为 final 字段生成构造方法，由 Spring 注入
public class KnowledgeRetrievalService {

    private final KnowledgeBaseMapper kbMapper;
    private final KbChunkMapper chunkMapper;
    private final EmbeddingService embeddingService;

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
        // 3. 把这些知识库下的切片全部查出来（SQL 里 left join 文档表带出 doc_name）
        List<KbChunk> chunks = chunkMapper.listByKbIds(tenantId, ids);
        if (chunks.isEmpty()) {
            return List.of();
        }

        // 4. 把数据库切片转成检索引擎需要的 IndexChunk，同时按 Embedding 模型缓存查询向量
        Map<String, float[]> queryVectors = new HashMap<>();
        List<IndexChunk> corpus = new ArrayList<>(chunks.size());
        for (KbChunk c : chunks) {
            String model = c.getEmbeddingModel();
            float[] vec = null;
            if (c.getEmbedding() != null && !c.getEmbedding().isBlank()) {
                try {
                    // 数据库里的向量是 JSON 字符串，解析回 float[]
                    vec = JsonUtil.parse(c.getEmbedding(), float[].class);
                } catch (Exception ignore) {
                    vec = null;
                }
            }
            // 同一个模型只算一次查询向量；如果切片向量和查询向量维度对不上，就放弃向量分（只用关键词）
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
        // 5. 交给检索引擎打分排序
        List<RetrievedChunk> results = RetrievalEngine.search(corpus, queryVectors, query, Math.max(1, topK), mode, vectorWeight);
        // 6. 按最低分阈值过滤
        if (minScore > 0) {
            return results.stream().filter(r -> r.getScore() >= minScore).toList();
        }
        return results;
    }
}
