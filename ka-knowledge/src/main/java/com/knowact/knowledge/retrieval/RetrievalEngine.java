package com.knowact.knowledge.retrieval;

import com.knowact.knowledge.chunk.TextTokenizer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 混合检索引擎：BM25 关键词检索 + 向量余弦检索，按权重融合
 */
public class RetrievalEngine {

    private static final double K1 = 1.5;
    private static final double B = 0.75;

    /**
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
        List<String> queryTokens = TextTokenizer.tokenize(query);
        Map<String, Integer> qtf = new HashMap<>();
        for (String t : queryTokens) {
            qtf.merge(t, 1, Integer::sum);
        }

        // 语料分词与 BM25 统计量
        List<Map<String, Integer>> tfs = new ArrayList<>(n);
        int[] docLens = new int[n];
        Map<String, Integer> df = new HashMap<>();
        long totalLen = 0;
        for (int i = 0; i < n; i++) {
            IndexChunk c = corpus.get(i);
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
            for (String t : new HashSet<>(tf.keySet())) {
                if (qtf.containsKey(t)) {
                    df.merge(t, 1, Integer::sum);
                }
            }
        }
        double avgdl = totalLen > 0 ? (double) totalLen / n : 1.0;

        double[] kwScores = new double[n];
        double maxKw = 0;
        for (int i = 0; i < n; i++) {
            Map<String, Integer> tf = tfs.get(i);
            double score = 0;
            for (Map.Entry<String, Integer> qe : qtf.entrySet()) {
                Integer f = tf.get(qe.getKey());
                if (f == null || f == 0) {
                    continue;
                }
                int dfq = df.getOrDefault(qe.getKey(), 0);
                double idf = Math.log(1 + (n - dfq + 0.5) / (dfq + 0.5));
                double denom = f + K1 * (1 - B + B * docLens[i] / avgdl);
                score += qe.getValue() * idf * (f * (K1 + 1)) / denom;
            }
            kwScores[i] = score;
            if (score > maxKw) {
                maxKw = score;
            }
        }

        double[] vecScores = new double[n];
        for (int i = 0; i < n; i++) {
            IndexChunk c = corpus.get(i);
            float[] qv = c.getEmbeddingModel() == null ? null : queryVectors.get(c.getEmbeddingModel());
            if (qv != null && c.getVector() != null && qv.length == c.getVector().length) {
                vecScores[i] = Math.max(0, cosine(qv, c.getVector()));
            }
        }

        String m = mode == null ? "hybrid" : mode.toLowerCase();
        List<RetrievedChunk> results = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double v = vecScores[i];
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
        results.sort(Comparator.comparingDouble(RetrievedChunk::getScore).reversed());
        return results.size() > topK ? new ArrayList<>(results.subList(0, topK)) : results;
    }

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

    private static double round(double v) {
        return Math.round(v * 10000.0) / 10000.0;
    }
}
