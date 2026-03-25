package com.yupi.yuaiagent.ontology.service;

import com.yupi.yuaiagent.ontology.config.OpenAiProperties;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;

import java.util.ArrayList;
import java.util.List;

/**
 * 基于 OpenAI 的向量服务
 */
public class OpenAiEmbeddingService implements EmbeddingService {
    private final EmbeddingModel embeddingModel;

    public OpenAiEmbeddingService(OpenAiProperties properties) {
        this.embeddingModel = OpenAiEmbeddingModel.builder()
                .apiKey(properties.getApiKey())
                .baseUrl(properties.getBaseUrl())
                .modelName(properties.getEmbeddingModel())
                .build();
    }

    @Override
    public List<Double> embed(String text) {
        if (text == null || text.isBlank()) {
            return new ArrayList<>();
        }
        Embedding embedding = embeddingModel.embed(text).content();
        float[] vector = embedding.vector();
        List<Double> result = new ArrayList<>(vector.length);
        for (float v : vector) {
            result.add((double) v);
        }
        return result;
    }
}
