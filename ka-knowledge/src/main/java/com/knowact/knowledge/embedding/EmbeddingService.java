package com.knowact.knowledge.embedding;

import com.knowact.common.exception.BizException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 向量化服务：接入阿里云百炼 text-embedding-v3（OpenAI 兼容接口，需在 .env 配置 EMBEDDING_API_KEY）。
 * 也可配置任意其他 OpenAI 兼容 Embedding 接口（如 BGE-M3）。
 */
@Slf4j
@Service
public class EmbeddingService {

    /** 模型信息：名称、提供方、维度、说明（维度 0 表示需要调用外部接口才知道） */
    public record ModelInfo(String name, String provider, int dim, String description) {
    }

    /** 已知外部模型的默认向量维度（仅用于列表展示，实际维度以接口返回为准） */
    private static final Map<String, Integer> EXTERNAL_DIMS = Map.of(
            "text-embedding-v3", 1024
    );

    /** 外部 Embedding 配置（来自 application.yml / .env） */
    @Value("${knowact.embedding.openai.name:text-embedding-v3}")
    private String openaiName;
    @Value("${knowact.embedding.openai.base-url:https://dashscope.aliyuncs.com/compatible-mode/v1}")
    private String openaiBaseUrl;
    @Value("${knowact.embedding.openai.api-key:}")
    private String openaiApiKey;

    /** Spring 提供的 HTTP 客户端，用来调用外部 Embedding 接口 */
    private final RestClient restClient = RestClient.create();

    /** 外部 Embedding 是否配置完整（模型名、接口地址、API Key 都不为空） */
    private boolean isConfigured() {
        return StringUtils.hasText(openaiName) && StringUtils.hasText(openaiBaseUrl) && StringUtils.hasText(openaiApiKey);
    }

    /**
     * 列出所有可用模型。
     * 配置完整时返回阿里云百炼 text-embedding-v3（前端模型下拉框默认取第一个）；
     * 未配置 API Key 时返回空列表。
     */
    public List<ModelInfo> listModels() {
        if (!isConfigured()) {
            return List.of();
        }
        int dim = EXTERNAL_DIMS.getOrDefault(openaiName, 0);
        return List.of(new ModelInfo(openaiName, "openai-compatible", dim, "OpenAI 兼容 Embedding 接口：" + openaiBaseUrl));
    }

    /** 判断模型名是否可用 */
    public boolean exists(String model) {
        return isConfigured() && model != null && model.equals(openaiName);
    }

    /** 默认向量模型：阿里云百炼 text-embedding-v3 */
    public String defaultModel() {
        if (!isConfigured()) {
            throw new BizException("未配置 Embedding 服务，请在 .env 中配置 EMBEDDING_API_KEY");
        }
        return openaiName;
    }

    /** 查询指定模型的向量维度，未知模型返回 0 */
    public int dimension(String model) {
        return listModels().stream()
                .filter(m -> m.name().equals(model))
                .mapToInt(ModelInfo::dim)
                .findFirst()
                .orElse(0);
    }

    /**
     * 批量把文本转成向量：返回列表与输入文本一一对应。
     * 只支持配置的 OpenAI 兼容 Embedding 模型（阿里云百炼 text-embedding-v3）。
     */
    public List<float[]> embed(String model, List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        if (!isConfigured()) {
            throw new BizException("未配置 Embedding 服务，请在 .env 中配置 EMBEDDING_API_KEY");
        }
        if (!openaiName.equals(model)) {
            throw new BizException("不支持的 Embedding 模型：" + model);
        }
        return openaiEmbed(model, texts);
    }

    /** 调用 OpenAI 兼容的 /embeddings 接口，每 10 条一批发送，按返回的 index 排序后组装向量 */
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
                // 接口返回顺序不保证与输入一致，按 index 字段排序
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

    /** 拼接外部接口地址：去掉 base-url 末尾斜杠，没有 /embeddings 后缀就补上 */
    private String embeddingsUrl() {
        String base = openaiBaseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base.endsWith("/embeddings") ? base : base + "/embeddings";
    }
}
