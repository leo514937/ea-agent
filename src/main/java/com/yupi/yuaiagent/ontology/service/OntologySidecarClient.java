package com.yupi.yuaiagent.ontology.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yupi.yuaiagent.ontology.config.OntologyProperties;
import com.yupi.yuaiagent.ontology.config.SidecarApiConfig;
import com.yupi.yuaiagent.ontology.model.ExtractionRequest;
import com.yupi.yuaiagent.ontology.model.ExtractionResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Python sidecar client.
 */
@Slf4j
@Service
public class OntologySidecarClient {
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(120);

    private final OntologyProperties properties;
    private final SidecarApiConfig sidecarApiConfig;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(CONNECT_TIMEOUT)
            .build();

    public OntologySidecarClient(OntologyProperties properties, SidecarApiConfig sidecarApiConfig) {
        this.properties = properties;
        this.sidecarApiConfig = sidecarApiConfig;
    }

    /**
     * Call the sidecar synchronously.
     */
    public ExtractionResponse extract(ExtractionRequest request) {
        try {
            String body = objectMapper.writeValueAsString(buildPayload(request));
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(properties.getSidecarBaseUrl() + "/extract"))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            ensureSuccessStatus(response.statusCode(), response.body());
            return objectMapper.readValue(response.body(), ExtractionResponse.class);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Failed to call sidecar: request interrupted", e);
        } catch (Exception e) {
            throw new RuntimeException("Failed to call sidecar: " + e.getMessage(), e);
        }
    }

    /**
     * Call the sidecar stream endpoint.
     */
    public InputStream extractStream(ExtractionRequest request) {
        try {
            String body = objectMapper.writeValueAsString(buildPayload(request));
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(properties.getSidecarBaseUrl() + "/extract/stream"))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Content-Type", "application/json")
                    .header("Accept", "text/event-stream")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<InputStream> response = httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                String errorBody = readErrorBody(response.body());
                throw new RuntimeException("Sidecar stream request failed: " + response.statusCode() + " " + errorBody);
            }
            return response.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Failed to call sidecar stream: request interrupted", e);
        } catch (Exception e) {
            throw new RuntimeException("Failed to call sidecar stream: " + e.getMessage(), e);
        }
    }

    private ExtractionRequest buildPayload(ExtractionRequest request) {
        ExtractionRequest payload = new ExtractionRequest();
        if (request != null) {
            payload.setContent(request.getContent());
            payload.setDocumentId(request.getDocumentId());
        }

        Map<String, Object> params = new LinkedHashMap<>();
        if (request != null && request.getParams() != null) {
            params.putAll(request.getParams());
        }

        Map<String, Object> runtimeConfig = sidecarApiConfig.toRuntimeMap();
        if (!runtimeConfig.isEmpty()) {
            params.put("runtimeConfig", runtimeConfig);
        }

        payload.setParams(params);
        return payload;
    }

    private void ensureSuccessStatus(int statusCode, String body) {
        if (statusCode >= 200 && statusCode < 300) {
            return;
        }
        throw new RuntimeException("Sidecar request failed: " + statusCode + " " + body);
    }

    private String readErrorBody(InputStream stream) {
        if (stream == null) {
            return "<empty body>";
        }
        try (InputStream inputStream = stream) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return "<failed to read error body: " + e.getMessage() + ">";
        }
    }
}
