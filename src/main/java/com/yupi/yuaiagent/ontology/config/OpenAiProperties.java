package com.yupi.yuaiagent.ontology.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * OpenAI 閰嶇疆鍙傛暟
 */
@Data
@ConfigurationProperties(prefix = "openai")
public class OpenAiProperties {
    private String apiKey;
    private String baseUrl = "https://api.openai.com/v1";
    private String embeddingModel = "text-embedding-3-small";
    private String l3l2Model = "gpt-4.1-mini";
    private String l1l0Model = "gpt-4.1-mini";
}

