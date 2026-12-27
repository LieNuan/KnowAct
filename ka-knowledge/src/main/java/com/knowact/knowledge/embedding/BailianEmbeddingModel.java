package com.knowact.knowledge.embedding;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Spring AI EmbeddingModel 适配器：把项目现有的阿里云百炼 EmbeddingService
 * 适配成 Spring AI 标准接口，供 SimpleVectorStore 使用。
 */
@Component
@RequiredArgsConstructor
public class BailianEmbeddingModel implements EmbeddingModel {

    private final EmbeddingService embeddingService;

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<String> texts = request.getInstructions();
        if (texts == null || texts.isEmpty()) {
            return new EmbeddingResponse(List.of());
        }
        String model = embeddingService.defaultModel();
        List<float[]> vectors = embeddingService.embed(model, texts);
        List<Embedding> results = new ArrayList<>(vectors.size());
        for (int i = 0; i < vectors.size(); i++) {
            results.add(new Embedding(vectors.get(i), i));
        }
        return new EmbeddingResponse(results);
    }

    @Override
    public float[] embed(Document document) {
        String model = embeddingService.defaultModel();
        return embeddingService.embed(model, List.of(document.getText())).get(0);
    }

    @Override
    public int dimensions() {
        return 1024;
    }
}
