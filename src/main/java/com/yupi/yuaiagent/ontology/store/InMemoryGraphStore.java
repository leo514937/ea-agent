package com.yupi.yuaiagent.ontology.store;

import com.yupi.yuaiagent.ontology.config.OntologyProperties;
import com.yupi.yuaiagent.ontology.model.GraphSnapshot;
import com.yupi.yuaiagent.ontology.model.OntologyEdge;
import com.yupi.yuaiagent.ontology.model.OntologyNode;
import com.yupi.yuaiagent.ontology.util.JsonFileStore;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * In-memory graph store with async persistence.
 */
@Slf4j
@Service
public class InMemoryGraphStore {
    private final Map<String, OntologyNode> nodes = new ConcurrentHashMap<>();
    private final Map<String, OntologyEdge> edges = new ConcurrentHashMap<>();
    private final JsonFileStore fileStore = new JsonFileStore();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final OntologyProperties properties;

    private ScheduledFuture<?> pendingFlush;

    public InMemoryGraphStore(OntologyProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void load() {
        try {
            File file = getGraphFile();
            GraphSnapshot snapshot = fileStore.read(file, GraphSnapshot.class);
            if (snapshot != null) {
                if (snapshot.getNodes() != null) {
                    for (OntologyNode node : snapshot.getNodes()) {
                        if (node != null && node.getId() != null) {
                            nodes.put(node.getId(), node);
                        }
                    }
                }
                if (snapshot.getEdges() != null) {
                    for (OntologyEdge edge : snapshot.getEdges()) {
                        if (edge != null) {
                            edges.put(buildEdgeKey(edge), edge);
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to load graph snapshot", e);
        }
    }

    public void upsertNode(OntologyNode node) {
        if (node == null || node.getId() == null) {
            return;
        }
        nodes.put(node.getId(), node);
        scheduleFlush();
    }

    public void upsertNodes(List<OntologyNode> nodeList) {
        if (nodeList == null) {
            return;
        }
        for (OntologyNode node : nodeList) {
            if (node != null && node.getId() != null) {
                nodes.put(node.getId(), node);
            }
        }
        scheduleFlush();
    }

    public void upsertEdges(List<OntologyEdge> edgeList) {
        if (edgeList == null) {
            return;
        }
        for (OntologyEdge edge : edgeList) {
            if (edge != null) {
                edges.put(buildEdgeKey(edge), edge);
            }
        }
        scheduleFlush();
    }

    public List<OntologyNode> listNodes() {
        return nodes.values().stream()
                .sorted(Comparator.comparing(OntologyNode::getId))
                .toList();
    }

    public List<OntologyEdge> listEdges() {
        return edges.values().stream()
                .sorted(Comparator
                        .comparing((OntologyEdge edge) -> Objects.toString(edge.getType(), ""))
                        .thenComparing(edge -> Objects.toString(edge.getFromId(), ""))
                        .thenComparing(edge -> Objects.toString(edge.getToId(), "")))
                .toList();
    }

    public OntologyNode getNode(String id) {
        return nodes.get(id);
    }

    public boolean hasNode(String id) {
        return nodes.containsKey(id);
    }

    public void clear() {
        nodes.clear();
        edges.clear();
        scheduleFlush();
    }

    private void scheduleFlush() {
        if (pendingFlush != null && !pendingFlush.isDone()) {
            pendingFlush.cancel(false);
        }
        pendingFlush = scheduler.schedule(this::flushToDisk, 1, TimeUnit.SECONDS);
    }

    private void flushToDisk() {
        try {
            GraphSnapshot snapshot = new GraphSnapshot();
            snapshot.setNodes(listNodes());
            snapshot.setEdges(listEdges());
            fileStore.write(getGraphFile(), snapshot);
        } catch (Exception e) {
            log.warn("Failed to persist graph snapshot", e);
        }
    }

    private File getGraphFile() {
        return new File(properties.getStoragePath(), "graph.json");
    }

    private String buildEdgeKey(OntologyEdge edge) {
        return "%s|%s|%s|%s".formatted(
                Objects.toString(edge.getType(), ""),
                Objects.toString(edge.getFromId(), ""),
                Objects.toString(edge.getToId(), ""),
                Objects.toString(edge.getProperties(), "")
        );
    }
}
