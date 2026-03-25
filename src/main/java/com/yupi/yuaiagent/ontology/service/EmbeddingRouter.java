package com.yupi.yuaiagent.ontology.service;

import com.yupi.yuaiagent.ontology.config.OpenAiProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Embedding router: prefer OpenAI when configured, otherwise fall back to hash vectors.
 */
@Slf4j
@Service
public class EmbeddingRouter implements EmbeddingService {
    private final OpenAiProperties properties;
    private final HashEmbeddingService hashEmbeddingService = new HashEmbeddingService(128);
    private volatile OpenAiEmbeddingService openAiEmbeddingService;

    public EmbeddingRouter(OpenAiProperties properties) {
        this.properties = properties;
    }

    @Override
    public List<Double> embed(String text) {
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()
            || properties.getEmbeddingModel() == null || properties.getEmbeddingModel().isBlank()) {
            log.warn("OpenAI embedding is not configured, falling back to hash embedding");
            return hashEmbeddingService.embed(text);
        }
        return getOpenAiEmbeddingService().embed(text);
    }

    private OpenAiEmbeddingService getOpenAiEmbeddingService() {
        OpenAiEmbeddingService service = openAiEmbeddingService;
        if (service != null) {
            return service;
        }
        synchronized (this) {
            if (openAiEmbeddingService == null) {
                openAiEmbeddingService = new OpenAiEmbeddingService(properties);
            }
            return openAiEmbeddingService;
        }
    }
}
