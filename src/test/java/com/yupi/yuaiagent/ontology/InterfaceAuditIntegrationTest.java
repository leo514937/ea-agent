package com.yupi.yuaiagent.ontology;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer.OrderAnnotation;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestMethodOrder(OrderAnnotation.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class InterfaceAuditIntegrationTest {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final Path STORAGE_DIR = Path.of("target", "interface-audit", UUID.randomUUID().toString());
    private static final TestSidecarServer SIDECAR = new TestSidecarServer();

    static {
        try {
            Files.createDirectories(STORAGE_DIR);
        } catch (IOException e) {
            throw new RuntimeException("Failed to create test storage", e);
        }
    }

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        SIDECAR.start();
        registry.add("ontology.extraction.storage-path", () -> STORAGE_DIR.toString());
        registry.add("ontology.extraction.sidecar-base-url", SIDECAR::baseUrl);
        registry.add("openai.api-key", () -> "");
        registry.add("openai.embedding-model", () -> "");
    }

    @LocalServerPort
    private int port;

    private final HttpClient httpClient = HttpClient.newBuilder().build();
    private JsonNode lastSyncExtraction;

    @BeforeEach
    void resetSidecarMode() {
        SIDECAR.resetFailures();
    }

    @AfterAll
    void tearDown() throws IOException {
        SIDECAR.stop();
        if (Files.exists(STORAGE_DIR)) {
            try (var walk = Files.walk(STORAGE_DIR)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ignored) {
                        // Best effort cleanup for test-only storage.
                    }
                });
            }
        }
    }

    @Test
    @Order(1)
    void coldStartEndpointsReturnStableEmptyContracts() throws Exception {
        JsonNode l3Graph = readJson(get("/api/graph/l3"));
        assertThat(l3Graph.path("nodes")).isEmpty();
        assertThat(l3Graph.path("edges")).isEmpty();

        JsonNode reviewPending = readJson(postNoBody("/api/review/pending"));
        assertThat(reviewPending.path("items")).isEmpty();
        assertThat(reviewPending.path("message").asText()).isNotBlank();

        JsonNode reviewDiff = readJson(postNoBody("/api/review/diff"));
        assertThat(reviewDiff.path("diff")).isEmpty();
        assertThat(reviewDiff.path("message").asText()).isNotBlank();

        JsonNode quality = readJson(postNoBody("/api/quality/check"));
        assertThat(quality.path("passed").asBoolean()).isTrue();
        assertThat(quality.path("issues")).isEmpty();

        assertThat(get("/api/graph/node/UNKNOWN").statusCode()).isEqualTo(404);
        assertThat(get("/api/graph/chunk/UNKNOWN").statusCode()).isEqualTo(404);
        assertThat(get("/api/graph/trace/UNKNOWN").statusCode()).isEqualTo(404);
    }

    @Test
    @Order(2)
    void chunkIndexingEnablesRagAndChunkLookup() throws Exception {
        JsonNode indexResponse = readPossiblyEmptyJson(postJson("/api/ontology/chunks/index", """
                {
                  "chunks": [
                    {
                      "id": "chunk-telemetry",
                      "text": "Telemetry current is stable at 80mA.",
                      "metadata": {
                        "source": "audit"
                      }
                    }
                  ]
                }
                """));
        assertThat(indexResponse).isNull();

        JsonNode ragSearch = readJson(postJson("/api/ontology/rag/search", """
                {
                  "query": "telemetry current 80mA",
                  "topK": 1
                }
                """));
        assertThat(ragSearch.path("chunks")).hasSize(1);
        assertThat(ragSearch.path("chunks").get(0).path("id").asText()).isEqualTo("chunk-telemetry");

        JsonNode chunk = readJson(get("/api/graph/chunk/chunk-telemetry"));
        assertThat(chunk.path("text").asText()).contains("80mA");
    }

    @Test
    @Order(3)
    void syncExtractionPersistsGraphTraceAndChunkLink() throws Exception {
        JsonNode extraction = readJson(postJson("/api/ontology/extract", """
                {
                  "content": "Mock architecture content for extraction"
                }
                """));
        lastSyncExtraction = extraction;

        assertThat(extraction.path("nodes")).hasSize(5);
        assertThat(extraction.path("edges")).hasSize(4);
        assertThat(extraction.path("arbitration").path("issues")).isEmpty();
        assertThat(extraction.path("nodes").get(0).path("chunkId").asText()).startsWith("source-");

        JsonNode l3Graph = readJson(get("/api/graph/l3"));
        assertThat(l3Graph.path("nodes")).hasSize(2);
        assertThat(l3Graph.path("edges")).hasSize(1);

        JsonNode node = readJson(get("/api/graph/node/L3-ESP"));
        assertThat(node.path("name").asText()).isEqualTo("Telemetry Module");
        assertThat(node.path("chunkId").asText()).startsWith("source-");

        JsonNode chunk = readJson(get("/api/graph/chunk/" + node.path("chunkId").asText()));
        assertThat(chunk.path("text").asText()).isEqualTo("Mock architecture content for extraction");

        JsonNode trace = readJson(get("/api/graph/trace/L3-ESP"));
        assertThat(trace.path("nodes")).hasSize(5);
        assertThat(trace.path("edges")).hasSize(4);
    }

    @Test
    @Order(4)
    void streamExtractionEmitsStagesAndReturnsChunkLinkedFinalPayload() throws Exception {
        HttpResponse<String> response = postSse("/api/ontology/extract/sse", """
                {
                  "content": "Mock architecture content for extraction"
                }
                """);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("event:message");
        assertThat(response.body()).contains("event:stage");
        assertThat(response.body()).contains("event:final");

        JsonNode finalPayload = OBJECT_MAPPER.readTree(extractEventPayload(response.body(), "final"));
        assertThat(finalPayload.path("nodes")).hasSize(lastSyncExtraction.path("nodes").size());
        assertThat(finalPayload.path("edges")).hasSize(lastSyncExtraction.path("edges").size());
        assertThat(finalPayload.path("nodes").get(0).path("chunkId").asText())
                .isEqualTo(lastSyncExtraction.path("nodes").get(0).path("chunkId").asText());
        assertThat(finalPayload.path("raw")).isEqualTo(lastSyncExtraction.path("raw"));
    }

    @Test
    @Order(5)
    void arbitratorQuerySupportsKnownTemplatesAndFallback() throws Exception {
        JsonNode l3Connects = readJson(postJson("/api/ontology/arbitrator/query", """
                {
                  "template": "L3_CONNECTS"
                }
                """));
        assertThat(l3Connects.path("nodes")).hasSize(2);
        assertThat(l3Connects.path("edges")).isNotEmpty();

        JsonNode trace = readJson(postJson("/api/ontology/arbitrator/query", """
                {
                  "template": "TRACE",
                  "params": {
                    "l3Id": "L3-ESP"
                  }
                }
                """));
        assertThat(trace.path("nodes").toString()).contains("L0-PWR");

        JsonNode fallback = readJson(postJson("/api/ontology/arbitrator/query", """
                {
                  "template": "UNKNOWN"
                }
                """));
        assertThat(fallback.path("nodes")).hasSizeGreaterThanOrEqualTo(5);
        assertThat(fallback.path("edges")).hasSizeGreaterThanOrEqualTo(4);
    }

    @Test
    @Order(6)
    void physicsCheckValidatesHappyAndErrorPaths() throws Exception {
        JsonNode valid = readJson(postJson("/api/ontology/arbitrator/physics-check", """
                {
                  "constraints": {
                    "unit": "mA",
                    "value": 80
                  }
                }
                """));
        assertThat(valid.path("passed").asBoolean()).isTrue();
        assertThat(valid.path("issues")).isEmpty();

        JsonNode missingUnit = readJson(postJson("/api/ontology/arbitrator/physics-check", """
                {
                  "constraints": {
                    "value": 80
                  }
                }
                """));
        assertThat(missingUnit.path("passed").asBoolean()).isFalse();
        assertThat(missingUnit.path("issues").toString()).contains("unit");

        JsonNode missingValue = readJson(postJson("/api/ontology/arbitrator/physics-check", """
                {
                  "constraints": {
                    "unit": "mA"
                  }
                }
                """));
        assertThat(missingValue.path("passed").asBoolean()).isFalse();
        assertThat(missingValue.path("issues").toString()).contains("value");

        JsonNode empty = readJson(postJson("/api/ontology/arbitrator/physics-check", "{}"));
        assertThat(empty.path("passed").asBoolean()).isFalse();
        assertThat(empty.path("issues")).isNotEmpty();
    }

    @Test
    @Order(7)
    void repeatedExtractionsDoNotAccumulateDuplicateConnectsEdges() throws Exception {
        int before = readJson(get("/api/graph/l3")).path("edges").size();

        JsonNode extraction = readJson(postJson("/api/ontology/extract", """
                {
                  "content": "Mock architecture content for extraction"
                }
                """));
        assertThat(extraction.path("nodes")).hasSize(5);

        int after = readJson(get("/api/graph/l3")).path("edges").size();
        assertThat(after).isEqualTo(before);
    }

    @Test
    @Order(8)
    void blankExtractionContentReturnsBadRequest() throws Exception {
        HttpResponse<String> response = postJson("/api/ontology/extract", """
                {
                  "content": "   "
                }
                """);
        assertThat(response.statusCode()).isEqualTo(400);
    }

    @Test
    @Order(9)
    void syncExtractionReturnsBadGatewayWhenSidecarFails() throws Exception {
        SIDECAR.setFailExtract(true);
        HttpResponse<String> response = postJson("/api/ontology/extract", """
                {
                  "content": "This call should fail"
                }
                """);
        assertThat(response.statusCode()).isEqualTo(502);
    }

    @Test
    @Order(10)
    void sseExtractionEmitsErrorEventWhenSidecarFails() throws Exception {
        SIDECAR.setFailStream(true);
        HttpResponse<String> response = postSse("/api/ontology/extract/sse", """
                {
                  "content": "This stream should fail"
                }
                """);
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.body()).contains("event:error");
        assertThat(response.body()).doesNotContain("event:final");
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + path))
                .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> postNoBody(String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + path))
                .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> postJson(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + path))
                .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> postSse(String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl() + path))
                .header(HttpHeaders.ACCEPT, MediaType.TEXT_EVENT_STREAM_VALUE)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private JsonNode readJson(HttpResponse<String> response) throws Exception {
        assertThat(response.statusCode()).isBetween(200, 299);
        assertThat(response.body()).isNotBlank();
        return OBJECT_MAPPER.readTree(response.body());
    }

    private JsonNode readPossiblyEmptyJson(HttpResponse<String> response) throws Exception {
        assertThat(response.statusCode()).isBetween(200, 299);
        if (response.body() == null || response.body().isBlank()) {
            return null;
        }
        return OBJECT_MAPPER.readTree(response.body());
    }

    private String extractEventPayload(String body, String eventName) {
        String[] blocks = body.split("(?:\\r?\\n){2}");
        for (String block : blocks) {
            String currentEvent = null;
            List<String> dataLines = new ArrayList<>();
            for (String line : block.split("\\r?\\n")) {
                if (line.startsWith("event:")) {
                    currentEvent = line.substring(6).trim();
                } else if (line.startsWith("data:")) {
                    dataLines.add(line.substring(5).trim());
                }
            }
            if (eventName.equals(currentEvent)) {
                return String.join("\n", dataLines);
            }
        }
        return null;
    }

    private String baseUrl() {
        return "http://localhost:" + port;
    }

    private static final class TestSidecarServer {
        private final AtomicBoolean failExtract = new AtomicBoolean(false);
        private final AtomicBoolean failStream = new AtomicBoolean(false);
        private HttpServer server;

        synchronized void start() {
            if (server != null) {
                return;
            }
            try {
                server = HttpServer.create(new InetSocketAddress(0), 0);
                server.setExecutor(Executors.newCachedThreadPool());
                server.createContext("/health", this::handleHealth);
                server.createContext("/extract", this::handleExtract);
                server.createContext("/extract/stream", this::handleExtractStream);
                server.start();
            } catch (IOException e) {
                throw new RuntimeException("Failed to start test sidecar", e);
            }
        }

        synchronized void stop() {
            if (server != null) {
                server.stop(0);
                server = null;
            }
        }

        String baseUrl() {
            return "http://localhost:" + server.getAddress().getPort();
        }

        void setFailExtract(boolean value) {
            failExtract.set(value);
        }

        void setFailStream(boolean value) {
            failStream.set(value);
        }

        void resetFailures() {
            failExtract.set(false);
            failStream.set(false);
        }

        private void handleHealth(HttpExchange exchange) throws IOException {
            writeJson(exchange, 200, Map.of("status", "ok"));
        }

        private void handleExtract(HttpExchange exchange) throws IOException {
            if (failExtract.get()) {
                writeText(exchange, 500, MediaType.APPLICATION_JSON_VALUE, "{\"error\":\"extract failed\"}");
                return;
            }
            writeJson(exchange, 200, extractionResponse());
        }

        private void handleExtractStream(HttpExchange exchange) throws IOException {
            if (failStream.get()) {
                writeText(exchange, 500, MediaType.TEXT_PLAIN_VALUE, "stream failed");
                return;
            }
            Map<String, Object> response = extractionResponse();
            Map<String, Object> raw = castMap(response.get("raw"));
            String sseBody = String.join("\n\n",
                    sseEvent("message", "starting extraction"),
                    sseEvent("stage", OBJECT_MAPPER.writeValueAsString(Map.of("stage", "L3_L2", "payload", raw.get("l3l2")))),
                    sseEvent("message", "l3 l2 complete"),
                    sseEvent("stage", OBJECT_MAPPER.writeValueAsString(Map.of("stage", "L1_L0", "payload", raw.get("l1l0")))),
                    sseEvent("message", "l1 l0 complete"),
                    sseEvent("stage", OBJECT_MAPPER.writeValueAsString(Map.of("stage", "ARBITRATOR", "payload", response.get("arbitration")))),
                    sseEvent("final", OBJECT_MAPPER.writeValueAsString(response))
            ) + "\n\n";
            writeText(exchange, 200, MediaType.TEXT_EVENT_STREAM_VALUE, sseBody);
        }

        private void writeJson(HttpExchange exchange, int statusCode, Object body) throws IOException {
            writeText(exchange, statusCode, MediaType.APPLICATION_JSON_VALUE, OBJECT_MAPPER.writeValueAsString(body));
        }

        private void writeText(HttpExchange exchange, int statusCode, String contentType, String body) throws IOException {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set(HttpHeaders.CONTENT_TYPE, contentType + ";charset=UTF-8");
            exchange.sendResponseHeaders(statusCode, bytes.length);
            try (OutputStream outputStream = exchange.getResponseBody()) {
                outputStream.write(bytes);
            } finally {
                exchange.close();
            }
        }

        @SuppressWarnings("unchecked")
        private Map<String, Object> castMap(Object value) {
            return (Map<String, Object>) value;
        }

        private String sseEvent(String event, String data) {
            return "event:" + event + "\n" + "data:" + data;
        }

        private Map<String, Object> extractionResponse() {
            Map<String, Object> l3Esp = node("L3-ESP", "L3", List.of("TelemetryModule"), "Telemetry Module", Map.of("category", "sensor"));
            Map<String, Object> l3Gateway = node("L3-GW", "L3", List.of("Gateway"), "Gateway Module", Map.of("category", "network"));
            Map<String, Object> l2Comm = node("L2-COMM", "L2", List.of("Module"), "Wireless Stack", Map.of("protocol", "BLE"));
            Map<String, Object> l1Req = node("L1-REQ", "L1", List.of("Requirement"), "Transmit Telemetry", Map.of("priority", "high"));
            Map<String, Object> l0Power = node("L0-PWR", "L0", List.of("Constraint"), "Power Budget", Map.of("unit", "mA", "value", 80));

            Map<String, Object> connect = edge("E-L3", "CONNECTS_TO", "L3-ESP", "L3-GW", Map.of("channel", "wireless"));
            Map<String, Object> l3ToL2 = edge("E-L3-L2", "SUPPORTED_BY", "L3-ESP", "L2-COMM", Map.of());
            Map<String, Object> l2ToL1 = edge("E-L2-L1", "IMPLEMENTS", "L2-COMM", "L1-REQ", Map.of());
            Map<String, Object> l1ToL0 = edge("E-L1-L0", "CONSTRAINED_BY", "L1-REQ", "L0-PWR", Map.of());

            Map<String, Object> l3l2 = new LinkedHashMap<>();
            l3l2.put("l3_entities", List.of(
                    Map.of("id", "L3-ESP", "name", "Telemetry Module", "labels", List.of("TelemetryModule")),
                    Map.of("id", "L3-GW", "name", "Gateway Module", "labels", List.of("Gateway"))
            ));
            l3l2.put("l2_modules", List.of(
                    Map.of("id", "L2-COMM", "name", "Wireless Stack")
            ));
            l3l2.put("connections", List.of(
                    Map.of("from", "L3-ESP", "to", "L3-GW", "type", "CONNECTS_TO"),
                    Map.of("from", "L3-ESP", "to", "L2-COMM", "type", "SUPPORTED_BY")
            ));

            Map<String, Object> l1l0 = new LinkedHashMap<>();
            l1l0.put("l1_requirements", List.of(
                    Map.of("id", "L1-REQ", "name", "Transmit Telemetry")
            ));
            l1l0.put("l0_constraints", List.of(
                    Map.of("id", "L0-PWR", "name", "Power Budget", "unit", "mA", "value", 80)
            ));
            l1l0.put("relations", List.of(
                    Map.of("from", "L2-COMM", "to", "L1-REQ", "type", "IMPLEMENTS"),
                    Map.of("from", "L1-REQ", "to", "L0-PWR", "type", "CONSTRAINED_BY")
            ));

            Map<String, Object> response = new LinkedHashMap<>();
            response.put("nodes", List.of(l3Esp, l3Gateway, l2Comm, l1Req, l0Power));
            response.put("edges", List.of(connect, l3ToL2, l2ToL1, l1ToL0));
            response.put("arbitration", Map.of("issues", List.of()));
            response.put("raw", Map.of(
                    "l3l2", l3l2,
                    "l1l0", l1l0,
                    "rag", List.of()
            ));
            return response;
        }

        private Map<String, Object> node(String id, String level, List<String> labels, String name, Map<String, Object> attributes) {
            Map<String, Object> node = new LinkedHashMap<>();
            node.put("id", id);
            node.put("level", level);
            node.put("labels", labels);
            node.put("name", name);
            node.put("attributes", attributes);
            return node;
        }

        private Map<String, Object> edge(String id, String type, String fromId, String toId, Map<String, Object> properties) {
            Map<String, Object> edge = new LinkedHashMap<>();
            edge.put("id", id);
            edge.put("type", type);
            edge.put("fromId", fromId);
            edge.put("toId", toId);
            edge.put("properties", properties);
            return edge;
        }
    }
}
