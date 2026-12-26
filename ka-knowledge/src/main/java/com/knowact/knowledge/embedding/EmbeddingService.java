package com.knowact.knowledge.embedding;

import com.knowact.common.exception.BizException;
import com.knowact.knowledge.chunk.TextTokenizer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 向量化服务：
 * - local-hash-512 / local-hash-1024：本地哈希向量（离线可用，无需外部 Embedding 服务）
 * - 配置 knowact.embedding.openai.* 后可接入任意 OpenAI 兼容 Embedding 接口（如通义 text-embedding-v3、BGE-M3）
 */
@Slf4j
@Service
public class EmbeddingService {

    public record ModelInfo(String name, String provider, int dim, String description) {
    }

    private static final Map<String, Integer> LOCAL_MODELS = Map.of(
            "local-hash-512", 512,
            "local-hash-1024", 1024
    );

    @Value("${knowact.embedding.openai.name:}")
    private String openaiName;
    @Value("${knowact.embedding.openai.base-url:}")
    private String openaiBaseUrl;
    @Value("${knowact.embedding.openai.api-key:}")
    private String openaiApiKey;

    private final RestClient restClient = RestClient.create();

    public List<ModelInfo> listModels() {
        List<ModelInfo> models = new ArrayList<>();
        models.add(new ModelInfo("local-hash-512", "local", 512, "本地哈希向量（字符二元组，512 维，离线可用）"));
        models.add(new ModelInfo("local-hash-1024", "local", 1024, "本地哈希向量（字符二元组，1024 维，离线可用）"));
        if (StringUtils.hasText(openaiName) && StringUtils.hasText(openaiBaseUrl) && StringUtils.hasText(openaiApiKey)) {
            models.add(new ModelInfo(openaiName, "openai-compatible", 0, "OpenAI 兼容 Embedding 接口：" + openaiBaseUrl));
        }
        return models;
    }

    public boolean exists(String model) {
        return model != null && listModels().stream().anyMatch(m -> m.name().equals(model));
    }

    public List<float[]> embed(String model, List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        if (LOCAL_MODELS.containsKey(model)) {
            return localEmbed(texts, LOCAL_MODELS.get(model));
        }
        if (StringUtils.hasText(openaiName) && model.equals(openaiName)) {
            return openaiEmbed(model, texts);
        }
        throw new BizException("不支持的 Embedding 模型：" + model);
    }

    private List<float[]> localEmbed(List<String> texts, int dim) {
        List<float[]> vectors = new ArrayList<>(texts.size());
        for (String text : texts) {
            float[] vec = new float[dim];
            Map<String, Integer> tf = new HashMap<>();
            for (String token : TextTokenizer.tokenize(text)) {
                tf.merge(token, 1, Integer::sum);
            }
            for (Map.Entry<String, Integer> e : tf.entrySet()) {
                int h = e.getKey().hashCode();
                int idx = Math.floorMod(h, dim);
                float sign = ((h >>> 16) & 1) == 0 ? 1f : -1f;
                vec[idx] += sign * (1f + (float) Math.log(e.getValue()));
            }
            normalize(vec);
            vectors.add(vec);
        }
        return vectors;
    }

    private List<float[]> openaiEmbed(String model, List<String> texts) {
        List<float[]> result = new ArrayList<>();
        int batchSize = 10;
        for (int i = 0; i < texts.size(); i += batchSize) {
            List<String> batch = texts.subList(i, Math.min(texts.size(), i + batchSize));
            Map<String, Object> body = Map.of("model", model, "input", batch);
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> resp = restClient.post()
                        .uri(embeddingsUrl())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + openaiApiKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body)
                        .retrieve()
                        .body(Map.class);
                if (resp == null || !(resp.get("data") instanceof List<?> data)) {
                    throw new BizException("Embedding 接口返回格式异常");
                }
                List<Map<String, Object>> items = new ArrayList<>();
                for (Object o : data) {
                    if (o instanceof Map<?, ?> m) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> item = (Map<String, Object>) m;
                        items.add(item);
                    }
                }
                items.sort(Comparator.comparingInt(item -> ((Number) item.getOrDefault("index", 0)).intValue()));
                for (Map<String, Object> item : items) {
                    if (!(item.get("embedding") instanceof List<?> arr)) {
                        throw new BizException("Embedding 接口未返回向量");
                    }
                    float[] vec = new float[arr.size()];
                    for (int k = 0; k < arr.size(); k++) {
                        vec[k] = ((Number) arr.get(k)).floatValue();
                    }
                    result.add(vec);
                }
            } catch (BizException e) {
                throw e;
            } catch (Exception e) {
                log.error("调用 Embedding 接口失败", e);
                throw new BizException("Embedding 服务调用失败：" + e.getMessage());
            }
        }
        return result;
    }

    private String embeddingsUrl() {
        String base = openaiBaseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base.endsWith("/embeddings") ? base : base + "/embeddings";
    }

    private static void normalize(float[] vec) {
        double sum = 0;
        for (float v : vec) {
            sum += v * v;
        }
        if (sum <= 0) {
            return;
        }
        float norm = (float) Math.sqrt(sum);
        for (int i = 0; i < vec.length; i++) {
            vec[i] /= norm;
        }
    }
}
