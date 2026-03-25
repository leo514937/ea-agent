package com.yupi.yuaiagent.ontology.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yupi.yuaiagent.ontology.model.Chunk;
import com.yupi.yuaiagent.ontology.model.ExtractionRecord;
import com.yupi.yuaiagent.ontology.model.ExtractionRecordStatus;
import com.yupi.yuaiagent.ontology.model.ExtractionRecordSummary;
import com.yupi.yuaiagent.ontology.model.ExtractionRequest;
import com.yupi.yuaiagent.ontology.model.ExtractionResponse;
import com.yupi.yuaiagent.ontology.model.ExtractionTaskStartResponse;
import com.yupi.yuaiagent.ontology.model.ExtractionTaskStopResponse;
import com.yupi.yuaiagent.ontology.model.OntologyEdge;
import com.yupi.yuaiagent.ontology.model.OntologyNode;
import com.yupi.yuaiagent.ontology.store.ExtractionRecordStore;
import com.yupi.yuaiagent.ontology.store.InMemoryGraphStore;
import com.yupi.yuaiagent.ontology.store.InMemoryVectorStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
public class ExtractionTaskService {
    private final OntologySidecarClient sidecarClient;
    private final ExtractionRecordStore recordStore;
    private final Neo4jGraphService neo4jGraphService;
    private final InMemoryGraphStore graphStore;
    private final InMemoryVectorStore vectorStore;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final Map<String, TaskContext> taskMap = new ConcurrentHashMap<>();

    public ExtractionTaskService(OntologySidecarClient sidecarClient,
                                 ExtractionRecordStore recordStore,
                                 Neo4jGraphService neo4jGraphService,
                                 InMemoryGraphStore graphStore,
                                 InMemoryVectorStore vectorStore) {
        this.sidecarClient = sidecarClient;
        this.recordStore = recordStore;
        this.neo4jGraphService = neo4jGraphService;
        this.graphStore = graphStore;
        this.vectorStore = vectorStore;
    }

    public ExtractionTaskStartResponse start(ExtractionRequest request) {
        return start(request, null);
    }

    public ExtractionResponse extractSync(ExtractionRequest request) {
        validateRequest(request);

        ExtractionRecord record = createRecord(request, null, "sync-" + UUID.randomUUID());
        try {
            ExtractionResponse response = sidecarClient.extract(request);
            applyFinalRecord(record, response);
            persistGraphAndChunks(record);
            record.setStatus(ExtractionRecordStatus.COMPLETED);
            record.setErrorMessage(null);
            record.setUpdatedAt(System.currentTimeMillis());
            recordStore.saveRecord(record);
            return response;
        } catch (Exception e) {
            record.setStatus(ExtractionRecordStatus.FAILED);
            record.setErrorMessage(Objects.toString(e.getMessage(), "Extraction task failed"));
            record.setUpdatedAt(System.currentTimeMillis());
            recordStore.saveRecord(record);
            throw e;
        }
    }

    public ExtractionTaskStartResponse refresh(String recordId) {
        ExtractionRecord previous = recordStore.getRecord(recordId);
        if (previous == null) {
            throw new IllegalArgumentException("Record not found: " + recordId);
        }

        ExtractionRequest request = new ExtractionRequest();
        request.setContent(previous.getContent());
        request.setDocumentId(previous.getDocumentId());
        request.setParams(previous.getParams() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(previous.getParams()));
        return start(request, recordId);
    }

    public ExtractionTaskStartResponse start(ExtractionRequest request, String parentRecordId) {
        validateRequest(request);

        String taskId = "task-" + UUID.randomUUID();
        ExtractionRecord record = createRecord(request, parentRecordId, taskId);

        TaskContext context = new TaskContext(taskId, record.getRecordId());
        taskMap.put(taskId, context);

        executor.submit(() -> executeTask(context, request, record));
        return new ExtractionTaskStartResponse(taskId, record.getRecordId());
    }

    public SseEmitter stream(String taskId) {
        return streamInternal(taskId, false);
    }

    public SseEmitter streamLegacy(String taskId) {
        return streamInternal(taskId, true);
    }

    public ExtractionTaskStopResponse stop(String taskId) {
        TaskContext context = taskMap.get(taskId);
        if (context == null) {
            return new ExtractionTaskStopResponse(taskId, "NOT_FOUND", "Task not found");
        }
        if (context.terminal.get()) {
            return new ExtractionTaskStopResponse(taskId, "IGNORED", "Task already finished");
        }

        context.cancelRequested.set(true);
        closeQuietly(context.stream);
        finalizeCancelled(context, "Task cancelled by user");
        return new ExtractionTaskStopResponse(taskId, "CANCELLED", "Task cancelled");
    }

    public List<ExtractionRecordSummary> listRecords() {
        return recordStore.listRecords();
    }

    public ExtractionRecord getRecord(String recordId) {
        return recordStore.getRecord(recordId);
    }

    public boolean deleteRecord(String recordId) {
        try {
            neo4jGraphService.deleteGraphByRecordId(recordId);
        } catch (Exception e) {
            log.warn("Failed to delete Neo4j graph for {}", recordId, e);
        }
        return recordStore.deleteRecord(recordId);
    }

    private SseEmitter streamInternal(String taskId, boolean legacy) {
        TaskContext context = taskMap.get(taskId);
        if (context == null) {
            throw new IllegalArgumentException("Task not found: " + taskId);
        }

        SseEmitter emitter = new SseEmitter(600_000L);
        emitter.onCompletion(() -> removeEmitter(context, emitter, legacy));
        emitter.onTimeout(() -> removeEmitter(context, emitter, legacy));
        emitter.onError((ex) -> removeEmitter(context, emitter, legacy));

        for (TaskEvent event : context.history) {
            try {
                emitter.send(SseEmitter.event().name(event.name).data(toEventPayload(event.name, event.data, legacy)));
            } catch (Exception ignored) {
                removeEmitter(context, emitter, legacy);
                return emitter;
            }
        }

        if (context.terminal.get()) {
            emitter.complete();
            return emitter;
        }

        if (legacy) {
            context.legacyEmitters.add(emitter);
        } else {
            context.emitters.add(emitter);
        }
        return emitter;
    }

    private void executeTask(TaskContext context, ExtractionRequest request, ExtractionRecord record) {
        try (InputStream stream = sidecarClient.extractStream(request);
             BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {

            context.stream = stream;
            publish(context, "message", "Extraction task started");

            String line;
            String event = "message";
            StringBuilder dataBuilder = new StringBuilder();

            while ((line = reader.readLine()) != null) {
                if (context.cancelRequested.get()) {
                    finalizeCancelled(context, "Task cancelled by user");
                    return;
                }
                if (line.startsWith("event:")) {
                    event = line.substring(6).trim();
                } else if (line.startsWith("data:")) {
                    if (dataBuilder.length() > 0) {
                        dataBuilder.append('\n');
                    }
                    dataBuilder.append(line.substring(5).trim());
                } else if (line.isBlank()) {
                    handleEvent(context, record, event, dataBuilder.toString());
                    if (context.terminal.get()) {
                        return;
                    }
                    event = "message";
                    dataBuilder = new StringBuilder();
                }
            }

            handleEvent(context, record, event, dataBuilder.toString());
            if (!context.terminal.get()) {
                failTask(context, record, "Sidecar stream closed before terminal event");
            }
        } catch (Exception e) {
            if (context.cancelRequested.get()) {
                finalizeCancelled(context, "Task cancelled by user");
                return;
            }
            failTask(context, record, e.getMessage());
        } finally {
            closeQuietly(context.stream);
            context.stream = null;
        }
    }

    private void handleEvent(TaskContext context, ExtractionRecord record, String event, String data) {
        if (data == null || data.isBlank()) {
            return;
        }

        String normalizedEvent = (event == null || event.isBlank()) ? "message" : event;

        switch (normalizedEvent.toLowerCase()) {
            case "message" -> publish(context, "message", data);
            case "stage" -> {
                Object stagePayload = parseJsonOrText(data);
                updateStageResults(record, stagePayload);
                record.setUpdatedAt(System.currentTimeMillis());
                recordStore.saveRecord(record);
                publish(context, "stage", stagePayload);
            }
            case "final" -> {
                try {
                    ExtractionResponse response = objectMapper.readValue(data, ExtractionResponse.class);
                    applyFinalRecord(record, response);
                    persistGraphAndChunks(record);
                    record.setStatus(ExtractionRecordStatus.COMPLETED);
                    record.setErrorMessage(null);
                    record.setUpdatedAt(System.currentTimeMillis());
                    recordStore.saveRecord(record);
                    publish(context, "final", buildFinalPayload(context, record, response));
                    completeContext(context);
                } catch (Exception e) {
                    failTask(context, record, "Failed to parse final payload: " + e.getMessage());
                }
            }
            case "error" -> {
                Object errorPayload = parseJsonOrText(data);
                String message = extractErrorMessage(errorPayload, data);
                record.setStatus(ExtractionRecordStatus.FAILED);
                record.setErrorMessage(message);
                record.setUpdatedAt(System.currentTimeMillis());
                recordStore.saveRecord(record);
                publish(context, "error", errorPayload);
                completeContext(context);
            }
            default -> publish(context, "message", "[" + normalizedEvent + "] " + data);
        }
    }

    private ExtractionRecord createRecord(ExtractionRequest request, String parentRecordId, String taskId) {
        long now = System.currentTimeMillis();
        String recordId = "record-" + UUID.randomUUID();

        ExtractionRecord record = new ExtractionRecord();
        record.setRecordId(recordId);
        record.setTaskId(taskId);
        record.setParentRecordId(parentRecordId);
        record.setContent(request.getContent());
        record.setDocumentId(request.getDocumentId());
        record.setParams(request.getParams() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(request.getParams()));
        record.setStatus(ExtractionRecordStatus.RUNNING);
        record.setCreatedAt(now);
        record.setUpdatedAt(now);
        recordStore.saveRecord(record);
        return record;
    }

    private void validateRequest(ExtractionRequest request) {
        if (request == null || request.getContent() == null || request.getContent().isBlank()) {
            throw new IllegalArgumentException("Extraction content must not be blank");
        }
    }

    private Map<String, Object> buildFinalPayload(TaskContext context, ExtractionRecord record, ExtractionResponse response) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("taskId", context.taskId);
        payload.put("recordId", context.recordId);
        payload.put("response", response);
        payload.put("layers", record.getLayers());
        payload.put("interLevelEdges", record.getInterLevelEdges());
        payload.put("intraLevelEdges", record.getIntraLevelEdges());
        return payload;
    }

    private void applyFinalRecord(ExtractionRecord record, ExtractionResponse response) {
        List<OntologyNode> nodes = response.getNodes() == null ? Collections.emptyList() : response.getNodes();
        List<OntologyEdge> edges = response.getEdges() == null ? Collections.emptyList() : response.getEdges();

        record.setNodes(new ArrayList<>(nodes));
        record.setEdges(new ArrayList<>(edges));
        record.setArbitration(response.getArbitration() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(response.getArbitration()));
        record.setRaw(response.getRaw() == null ? new LinkedHashMap<>() : new LinkedHashMap<>(response.getRaw()));

        Map<String, List<OntologyNode>> layers = new LinkedHashMap<>();
        layers.put("L0", filterByLevel(nodes, "L0"));
        layers.put("L1", filterByLevel(nodes, "L1"));
        layers.put("L2", filterByLevel(nodes, "L2"));
        layers.put("L3", filterByLevel(nodes, "L3"));
        record.setLayers(layers);

        Map<String, String> levelById = new LinkedHashMap<>();
        for (OntologyNode node : nodes) {
            levelById.put(node.getId(), node.getLevel());
        }

        List<OntologyEdge> interLevelEdges = new ArrayList<>();
        List<OntologyEdge> intraLevelEdges = new ArrayList<>();
        for (OntologyEdge edge : edges) {
            String fromLevel = levelById.getOrDefault(edge.getFromId(), "");
            String toLevel = levelById.getOrDefault(edge.getToId(), "");
            if (!fromLevel.isBlank() && fromLevel.equalsIgnoreCase(toLevel)) {
                intraLevelEdges.add(edge);
            } else {
                interLevelEdges.add(edge);
            }
        }

        record.setInterLevelEdges(interLevelEdges);
        record.setIntraLevelEdges(intraLevelEdges);
    }

    private void persistGraphAndChunks(ExtractionRecord record) {
        String chunkId = ensureSourceChunk(record);
        if (chunkId != null) {
            for (OntologyNode node : record.getNodes()) {
                if (node != null && (node.getChunkId() == null || node.getChunkId().isBlank())) {
                    node.setChunkId(chunkId);
                }
            }
        }
        graphStore.upsertNodes(record.getNodes());
        graphStore.upsertEdges(record.getEdges());
    }

    private String ensureSourceChunk(ExtractionRecord record) {
        if (record.getContent() == null || record.getContent().isBlank()) {
            return null;
        }

        String chunkId = "source-" + UUID.nameUUIDFromBytes(record.getContent().getBytes(StandardCharsets.UTF_8));
        Chunk chunk = new Chunk();
        chunk.setId(chunkId);
        chunk.setText(record.getContent());

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("recordId", record.getRecordId());
        if (record.getDocumentId() != null && !record.getDocumentId().isBlank()) {
            metadata.put("documentId", record.getDocumentId());
        }
        chunk.setMetadata(metadata);
        vectorStore.indexChunks(List.of(chunk));
        return chunkId;
    }

    private List<OntologyNode> filterByLevel(List<OntologyNode> nodes, String level) {
        List<OntologyNode> filtered = new ArrayList<>();
        for (OntologyNode node : nodes) {
            if (node != null && level.equalsIgnoreCase(node.getLevel())) {
                filtered.add(node);
            }
        }
        return filtered;
    }

    private void updateStageResults(ExtractionRecord record, Object stagePayload) {
        if (!(stagePayload instanceof Map<?, ?> payloadMap)) {
            return;
        }
        Object stage = payloadMap.get("stage");
        if (stage == null) {
            return;
        }
        Object payload = payloadMap.get("payload");
        record.getStageResults().put(String.valueOf(stage), payload);
    }

    private Object parseJsonOrText(String data) {
        try {
            return objectMapper.readValue(data, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception ignored) {
            return data;
        }
    }

    private String extractErrorMessage(Object payload, String fallback) {
        if (payload instanceof Map<?, ?> map) {
            Object message = map.get("message");
            if (message != null && !String.valueOf(message).isBlank()) {
                return String.valueOf(message);
            }
            Object detail = map.get("detail");
            if (detail != null && !String.valueOf(detail).isBlank()) {
                return String.valueOf(detail);
            }
        }
        return fallback;
    }

    private void failTask(TaskContext context, ExtractionRecord record, String message) {
        String errorMessage = Objects.toString(message, "Extraction task failed");
        record.setStatus(ExtractionRecordStatus.FAILED);
        record.setErrorMessage(errorMessage);
        record.setUpdatedAt(System.currentTimeMillis());
        recordStore.saveRecord(record);
        publish(context, "error", Map.of("message", errorMessage, "taskId", context.taskId, "recordId", context.recordId));
        completeContext(context);
    }

    private void finalizeCancelled(TaskContext context, String message) {
        if (context.terminal.get()) {
            return;
        }
        ExtractionRecord record = recordStore.getRecord(context.recordId);
        if (record != null && record.getStatus() == ExtractionRecordStatus.RUNNING) {
            record.setStatus(ExtractionRecordStatus.CANCELLED);
            record.setErrorMessage(message);
            record.setUpdatedAt(System.currentTimeMillis());
            recordStore.saveRecord(record);
        }
        publish(context, "error", Map.of("message", message, "status", "CANCELLED", "taskId", context.taskId, "recordId", context.recordId));
        completeContext(context);
    }

    private void publish(TaskContext context, String name, Object data) {
        TaskEvent event = new TaskEvent(name, data);
        context.history.add(event);
        publishToEmitters(context.emitters, name, data, false);
        publishToEmitters(context.legacyEmitters, name, data, true);
    }

    private void publishToEmitters(List<SseEmitter> emitters, String name, Object data, boolean legacy) {
        List<SseEmitter> stale = new ArrayList<>();
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name(name).data(toEventPayload(name, data, legacy)));
            } catch (Exception e) {
                stale.add(emitter);
            }
        }
        if (!stale.isEmpty()) {
            emitters.removeAll(stale);
        }
    }

    private Object toEventPayload(String name, Object data, boolean legacy) {
        if (legacy && "final".equalsIgnoreCase(name) && data instanceof Map<?, ?> payload) {
            Object response = payload.get("response");
            return response != null ? response : data;
        }
        return data;
    }

    private void removeEmitter(TaskContext context, SseEmitter emitter, boolean legacy) {
        if (legacy) {
            context.legacyEmitters.remove(emitter);
        } else {
            context.emitters.remove(emitter);
        }
    }

    private void completeContext(TaskContext context) {
        context.terminal.set(true);
        completeEmitters(context.emitters);
        completeEmitters(context.legacyEmitters);
    }

    private void completeEmitters(List<SseEmitter> emitters) {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.complete();
            } catch (Exception ignored) {
                // ignored
            }
        }
        emitters.clear();
    }

    private void closeQuietly(InputStream stream) {
        if (stream == null) {
            return;
        }
        try {
            stream.close();
        } catch (Exception ignored) {
            // ignored
        }
    }

    private static final class TaskContext {
        private final String taskId;
        private final String recordId;
        private final AtomicBoolean terminal = new AtomicBoolean(false);
        private final AtomicBoolean cancelRequested = new AtomicBoolean(false);
        private final CopyOnWriteArrayList<TaskEvent> history = new CopyOnWriteArrayList<>();
        private final CopyOnWriteArrayList<SseEmitter> emitters = new CopyOnWriteArrayList<>();
        private final CopyOnWriteArrayList<SseEmitter> legacyEmitters = new CopyOnWriteArrayList<>();
        private volatile InputStream stream;

        private TaskContext(String taskId, String recordId) {
            this.taskId = taskId;
            this.recordId = recordId;
        }
    }

    private record TaskEvent(String name, Object data) {
    }
}
