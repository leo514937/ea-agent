package com.yupi.yuaiagent.ontology.config;

import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Sidecar runtime config built from application.yml API settings.
 */
@Component
public class SidecarApiConfig {
    private final OpenAiProperties openAiProperties;

    public SidecarApiConfig(OpenAiProperties openAiProperties) {
        this.openAiProperties = openAiProperties;
    }

    public Map<String, Object> toRuntimeMap() {
        Map<String, Object> runtime = new LinkedHashMap<>();
        putIfText(runtime, "openaiApiKey", openAiProperties.getApiKey());
        putIfText(runtime, "openaiBaseUrl", openAiProperties.getBaseUrl());
        putIfText(runtime, "l3l2Model", openAiProperties.getL3l2Model());
        putIfText(runtime, "l1l0Model", openAiProperties.getL1l0Model());
        return runtime;
    }

    private void putIfText(Map<String, Object> runtime, String key, String value) {
        if (value != null && !value.isBlank()) {
            runtime.put(key, value);
        }
    }
}
