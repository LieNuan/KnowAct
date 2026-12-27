package com.knowact.knowledge.retrieval;

import com.knowact.knowledge.chunk.TextTokenizer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * 混合检索引擎：BM25 关键词检索 + 向量余弦检索，按权重融合。
 * 纯静态工具类，不访问数据库，输入一组切片，输出按得分排序的 TopK。
 *
 * 最终得分公式：
 * - vector 模式：score = 向量余弦
 * - keyword 模式：score = BM25 / 本次最大 BM25（归一化到 0~1）
 * - hybrid 模式：score = vectorWeight * 向量余弦 + (1 - vectorWeight) * 归一化 BM25
 */
public class RetrievalEngine {

    /** BM25 参数 K1：控制词频饱和速度，常用 1.2~2.0 */
    private static final double K1 = 1.5;
    /** BM25 参数 B：控制文档长度归一化程度，0~1 */
    private static final double B = 0.75;

    /**
     * 内存向量检索版本（评测临时索引使用）：切片自带向量，按查询向量现场计算余弦。
     *
     * @param corpus       切片语料
     * @param queryVectors 按 Embedding 模型缓存的查询向量
     * @param query        查询文本
     * @param topK         返回条数
     * @param mode         hybrid / vector / keyword
     * @param vectorWeight hybrid 模式下向量得分权重
     */
    public static List<RetrievedChunk> search(List<IndexChunk> corpus, Map<String, float[]> queryVectors,
                                              String query, int topK, String mode, double vectorWeight) {
        if (corpus == null || corpus.isEmpty() || query == null || query.isBlank()) {
            return List.of();
        }
        int n = corpus.size();
        double[] vecScores = new double[n];
        for (int i = 0; i < n; i++) {
            IndexChunk c = corpus.get(i);
            float[] qv = c.getEmbeddingModel() == null ? null : queryVectors.get(c.getEmbeddingModel());
            if (qv != null && c.getVector() != null && qv.length == c.getVector().length) {
                vecScores[i] = Math.max(0, cosine(qv, c.getVector()));
            }
        }
        return searchWithScores(corpus, query, topK, mode, vectorWeight, vecScores);
    }

    /**
     * Redis 向量检索版本（运行时检索使用）：向量得分已经由 Redis 向量索引算好，
     * 这里只负责 BM25 关键词打分与混合融合。
     *
     * @param vectorScores chunkId -> 向量余弦得分（0~1）
     */
    public static List<RetrievedChunk> searchWithVectorScores(List<IndexChunk> corpus,
                                                              Map<Long, Double> vectorScores,
                                                              String query, int topK,
                                                              String mode, double vectorWeight) {
        if (corpus == null || corpus.isEmpty() || query == null || query.isBlank()) {
            return List.of();
        }
        double[] vecScores = new double[corpus.size()];
        for (int i = 0; i < corpus.size(); i++) {
            Long chunkId = corpus.get(i).getChunkId();
            if (chunkId != null && vectorScores != null) {
                vecScores[i] = Math.max(0, vectorScores.getOrDefault(chunkId, 0.0));
            }
        }
        return searchWithScores(corpus, query, topK, mode, vectorWeight, vecScores);
    }

    /**
     * 公共打分流程：BM25 关键词得分 + 传入的向量得分 -> 按模式融合 -> 排序取 TopK。
     */
    private static List<RetrievedChunk> searchWithScores(List<IndexChunk> corpus, String query, int topK,
                                                         String mode, double vectorWeight, double[] vecScores) {
        int n = corpus.size();
        // 1. 查询分词，并统计每个词在查询里出现的次数（qtf）
        List<String> queryTokens = TextTokenizer.tokenize(query);
        Map<String, Integer> qtf = new HashMap<>();
        for (String t : queryTokens) {
            qtf.merge(t, 1, Integer::sum);
        }

        // 2. 语料分词与 BM25 统计量：
        //    tfs[i]   = 第 i 个切片里每个词出现的次数
        //    docLens  = 每个切片的词数（文档长度）
        //    df       = 每个查询词出现在多少个切片里（文档频率）
        List<Map<String, Integer>> tfs = new ArrayList<>(n);
        int[] docLens = new int[n];
        Map<String, Integer> df = new HashMap<>();
        long totalLen = 0;
        for (int i = 0; i < n; i++) {
            IndexChunk c = corpus.get(i);
            // 分词结果缓存在切片对象上，避免重复分词
            if (c.getTokens() == null) {
                c.setTokens(TextTokenizer.tokenize(c.getContent()));
            }
            Map<String, Integer> tf = new HashMap<>();
            for (String t : c.getTokens()) {
                tf.merge(t, 1, Integer::sum);
            }
            tfs.add(tf);
            docLens[i] = c.getTokens().size();
            totalLen += docLens[i];
            // 只统计查询里出现过的词的 df（其他词不影响得分）
            for (String t : new HashSet<>(tf.keySet())) {
                if (qtf.containsKey(t)) {
                    df.merge(t, 1, Integer::sum);
                }
            }
        }
        // 所有切片的平均词数，用于 BM25 的长度归一化
        double avgdl = totalLen > 0 ? (double) totalLen / n : 1.0;

        // 3. 计算每个切片的 BM25 关键词得分
        double[] kwScores = new double[n];
        double maxKw = 0;
        for (int i = 0; i < n; i++) {
            Map<String, Integer> tf = tfs.get(i);
            double score = 0;
            for (Map.Entry<String, Integer> qe : qtf.entrySet()) {
                Integer f = tf.get(qe.getKey());
                if (f == null || f == 0) {
                    continue; // 这个词在切片里没出现，不计分
                }
                int dfq = df.getOrDefault(qe.getKey(), 0);
                // IDF：词越罕见，权重越高（出现在越少切片里越有价值）
                double idf = Math.log(1 + (n - dfq + 0.5) / (dfq + 0.5));
                // 分母：BM25 的词频饱和 + 文档长度归一化
                double denom = f + K1 * (1 - B + B * docLens[i] / avgdl);
                score += qe.getValue() * idf * (f * (K1 + 1)) / denom;
            }
            kwScores[i] = score;
            if (score > maxKw) {
                maxKw = score;
            }
        }

        // 4. 按模式融合得分，组装结果
        String m = mode == null ? "hybrid" : mode.toLowerCase();
        List<RetrievedChunk> results = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double v = vecScores[i];
            // 关键词得分除以本次最大值，归一化到 0~1，才能和余弦分（0~1）加权
            double k = maxKw > 0 ? kwScores[i] / maxKw : 0;
            double score;
            if ("vector".equals(m)) {
                score = v;
            } else if ("keyword".equals(m)) {
                score = k;
            } else {
                score = vectorWeight * v + (1 - vectorWeight) * k;
            }
            if (score <= 0) {
                continue;
            }
            IndexChunk c = corpus.get(i);
            results.add(new RetrievedChunk(c.getChunkId(), c.getDocId(), c.getDocName(), c.getKbId(),
                    c.getChunkIndex(), c.getContent(), round(score), round(v), round(k)));
        }
        // 5. 按得分从高到低排序，只取前 topK 条
        results.sort(Comparator.comparingDouble(RetrievedChunk::getScore).reversed());
        return results.size() > topK ? new ArrayList<>(results.subList(0, topK)) : results;
    }

    /** 余弦相似度：点积 / (模长a * 模长b)，返回 [-1, 1] */
    public static double cosine(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length || a.length == 0) {
            return 0;
        }
        double dot = 0;
        double na = 0;
        double nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        if (na == 0 || nb == 0) {
            return 0;
        }
        return dot / Math.sqrt(na * nb);
    }

    /** 保留 4 位小数 */
    private static double round(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }
}
