package com.yupi.yuaiagent.ontology.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yupi.yuaiagent.ontology.config.Neo4jProperties;
import com.yupi.yuaiagent.ontology.model.ExtractionRecord;
import com.yupi.yuaiagent.ontology.model.GraphResponse;
import com.yupi.yuaiagent.ontology.model.GraphXrExportResponse;
import com.yupi.yuaiagent.ontology.model.Neo4jNodeDetailsResponse;
import com.yupi.yuaiagent.ontology.model.OntologyEdge;
import com.yupi.yuaiagent.ontology.model.OntologyNode;
import jakarta.annotation.PreDestroy;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Config;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.neo4j.driver.Record;
import org.neo4j.driver.Result;
import org.neo4j.driver.Session;
import org.neo4j.driver.Values;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

@Service
public class Neo4jGraphService {
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final Driver driver;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public Neo4jGraphService(Neo4jProperties properties) {
        if (properties.getUri() == null || properties.getUri().isBlank()) {
            this.driver = null;
            return;
        }
        Config config = Config.builder()
                .withConnectionTimeout(2, TimeUnit.SECONDS)
                .withConnectionAcquisitionTimeout(2, TimeUnit.SECONDS)
                .withMaxTransactionRetryTime(1, TimeUnit.SECONDS)
                .build();

        this.driver = GraphDatabase.driver(
                properties.getUri(),
                AuthTokens.basic(
                        Objects.toString(properties.getUsername(), ""),
                        Objects.toString(properties.getPassword(), "")
                ),
                config
        );
    }

    @PreDestroy
    public void close() {
        if (driver != null) {
            driver.close();
        }
    }

    public void generateGraph(String recordId, ExtractionRecord record) {
        ensureDriver();
        List<OntologyNode> nodes = record.getNodes() == null ? Collections.emptyList() : record.getNodes();
        List<OntologyEdge> edges = record.getEdges() == null ? Collections.emptyList() : record.getEdges();

        try (Session session = driver.session()) {
            session.executeWrite(tx -> {
                tx.run("MATCH (n:OntologyNode {recordId:$recordId}) DETACH DELETE n", Values.parameters("recordId", recordId));

                Map<String, String> levelById = new HashMap<>();
                for (OntologyNode node : nodes) {
                    if (node == null || node.getId() == null) {
                        continue;
                    }
                    levelById.put(node.getId(), Objects.toString(node.getLevel(), ""));
                    tx.run(
                            "MERGE (n:OntologyNode {recordId:$recordId, nodeId:$nodeId}) " +
                                    "SET n.level=$level, n.name=$name, n.bizLabels=$labels, n.attributesJson=$attributesJson, n.chunkId=$chunkId",
                            Values.parameters(
                                    "recordId", recordId,
                                    "nodeId", node.getId(),
                                    "level", Objects.toString(node.getLevel(), ""),
                                    "name", Objects.toString(node.getName(), ""),
                                    "labels", node.getLabels() == null ? Collections.emptyList() : node.getLabels(),
                                    "attributesJson", toJson(node.getAttributes()),
                                    "chunkId", node.getChunkId()
                            )
                    );
                }

                for (OntologyEdge edge : edges) {
                    if (edge == null || edge.getFromId() == null || edge.getToId() == null) {
                        continue;
                    }
                    String relType = sanitizeRelationshipType(edge.getType());
                    String fromLevel = levelById.getOrDefault(edge.getFromId(), "");
                    String toLevel = levelById.getOrDefault(edge.getToId(), "");
                    boolean intraLevel = !fromLevel.isBlank() && fromLevel.equalsIgnoreCase(toLevel);
                    boolean interLevel = !intraLevel;
                    String edgeId = Objects.toString(edge.getId(), edge.getFromId() + "-" + edge.getToId() + "-" + relType);

                    tx.run(
                            "MATCH (a:OntologyNode {recordId:$recordId, nodeId:$fromId}), " +
                                    "(b:OntologyNode {recordId:$recordId, nodeId:$toId}) " +
                                    "MERGE (a)-[r:" + relType + " {recordId:$recordId, edgeId:$edgeId}]->(b) " +
                                    "SET r.propertiesJson=$propertiesJson, r.fromLevel=$fromLevel, r.toLevel=$toLevel, " +
                                    "r.intraLevel=$intraLevel, r.interLevel=$interLevel",
                            Values.parameters(
                                    "recordId", recordId,
                                    "edgeId", edgeId,
                                    "fromId", edge.getFromId(),
                                    "toId", edge.getToId(),
                                    "propertiesJson", toJson(edge.getProperties()),
                                    "fromLevel", fromLevel,
                                    "toLevel", toLevel,
                                    "intraLevel", intraLevel,
                                    "interLevel", interLevel
                            )
                    );
                }
                return null;
            });
        }
    }

    public GraphResponse queryGraph(String recordId) {
        ensureDriver();
        try (Session session = driver.session()) {
            List<OntologyNode> nodes = session.executeRead(tx -> {
                Result result = tx.run(
                        "MATCH (n:OntologyNode {recordId:$recordId}) " +
                                "RETURN n.nodeId AS nodeId, n.level AS level, n.name AS name, n.bizLabels AS labels, " +
                                "n.attributesJson AS attributesJson, n.attributes AS legacyAttributes, n.chunkId AS chunkId ORDER BY nodeId",
                        Values.parameters("recordId", recordId)
                );
                List<OntologyNode> list = new ArrayList<>();
                while (result.hasNext()) {
                    list.add(toNode(result.next()));
                }
                return list;
            });

            List<OntologyEdge> edges = session.executeRead(tx -> {
                Result result = tx.run(
                        "MATCH (a:OntologyNode {recordId:$recordId})-[r {recordId:$recordId}]->(b:OntologyNode {recordId:$recordId}) " +
                                "RETURN r.edgeId AS edgeId, type(r) AS type, a.nodeId AS fromId, b.nodeId AS toId, " +
                                "r.propertiesJson AS propertiesJson, r.properties AS legacyProperties ORDER BY edgeId",
                        Values.parameters("recordId", recordId)
                );
                List<OntologyEdge> list = new ArrayList<>();
                while (result.hasNext()) {
                    list.add(toEdge(result.next()));
                }
                return list;
            });

            GraphResponse response = new GraphResponse();
            response.setNodes(nodes);
            response.setEdges(edges);
            return response;
        }
    }

    public Neo4jNodeDetailsResponse queryNodeDetails(String recordId, String nodeId) {
        ensureDriver();
        try (Session session = driver.session()) {
            OntologyNode node = session.executeRead(tx -> {
                Result result = tx.run(
                        "MATCH (n:OntologyNode {recordId:$recordId, nodeId:$nodeId}) " +
                                "RETURN n.nodeId AS nodeId, n.level AS level, n.name AS name, n.bizLabels AS labels, " +
                                "n.attributesJson AS attributesJson, n.attributes AS legacyAttributes, n.chunkId AS chunkId",
                        Values.parameters("recordId", recordId, "nodeId", nodeId)
                );
                if (!result.hasNext()) {
                    return null;
                }
                return toNode(result.next());
            });

            if (node == null) {
                return null;
            }

            List<OntologyEdge> outgoing = session.executeRead(tx -> {
                Result result = tx.run(
                        "MATCH (n:OntologyNode {recordId:$recordId, nodeId:$nodeId})-[r {recordId:$recordId}]->(m:OntologyNode {recordId:$recordId}) " +
                                "RETURN r.edgeId AS edgeId, type(r) AS type, n.nodeId AS fromId, m.nodeId AS toId, " +
                                "r.propertiesJson AS propertiesJson, r.properties AS legacyProperties " +
                                "ORDER BY edgeId",
                        Values.parameters("recordId", recordId, "nodeId", nodeId)
                );
                List<OntologyEdge> list = new ArrayList<>();
                while (result.hasNext()) {
                    list.add(toEdge(result.next()));
                }
                return list;
            });

            List<OntologyEdge> incoming = session.executeRead(tx -> {
                Result result = tx.run(
                        "MATCH (m:OntologyNode {recordId:$recordId})-[r {recordId:$recordId}]->(n:OntologyNode {recordId:$recordId, nodeId:$nodeId}) " +
                                "RETURN r.edgeId AS edgeId, type(r) AS type, m.nodeId AS fromId, n.nodeId AS toId, " +
                                "r.propertiesJson AS propertiesJson, r.properties AS legacyProperties " +
                                "ORDER BY edgeId",
                        Values.parameters("recordId", recordId, "nodeId", nodeId)
                );
                List<OntologyEdge> list = new ArrayList<>();
                while (result.hasNext()) {
                    list.add(toEdge(result.next()));
                }
                return list;
            });

            Neo4jNodeDetailsResponse response = new Neo4jNodeDetailsResponse();
            response.setNode(node);
            response.setOutgoingEdges(outgoing);
            response.setIncomingEdges(incoming);
            return response;
        }
    }

    public void deleteGraphByRecordId(String recordId) {
        ensureDriver();
        try (Session session = driver.session()) {
            session.executeWrite(tx -> {
                tx.run("MATCH (n:OntologyNode {recordId:$recordId}) DETACH DELETE n", Values.parameters("recordId", recordId));
                return null;
            });
        }
    }

    public GraphXrExportResponse exportGraphXr(String recordId) {
        GraphResponse graph = queryGraph(recordId);
        Map<String, String> levelById = new LinkedHashMap<>();
        GraphXrExportResponse export = new GraphXrExportResponse();
        export.setRecordId(recordId);

        for (OntologyNode node : graph.getNodes()) {
            levelById.put(node.getId(), node.getLevel());
            GraphXrExportResponse.GraphXrNode exportNode = new GraphXrExportResponse.GraphXrNode();
            exportNode.setId(node.getId());
            exportNode.setLevel(node.getLevel());
            exportNode.setZLevel(toZLevel(node.getLevel()));
            exportNode.setName(node.getName());
            exportNode.setLabels(node.getLabels() == null ? Collections.emptyList() : node.getLabels());
            exportNode.setAttributes(node.getAttributes() == null ? Collections.emptyMap() : node.getAttributes());
            exportNode.setChunkId(node.getChunkId());
            export.getNodes().add(exportNode);
        }

        for (OntologyEdge edge : graph.getEdges()) {
            String fromLevel = levelById.getOrDefault(edge.getFromId(), "");
            String toLevel = levelById.getOrDefault(edge.getToId(), "");
            boolean intra = !fromLevel.isBlank() && fromLevel.equalsIgnoreCase(toLevel);

            GraphXrExportResponse.GraphXrEdge exportEdge = new GraphXrExportResponse.GraphXrEdge();
            exportEdge.setId(edge.getId());
            exportEdge.setType(edge.getType());
            exportEdge.setFromId(edge.getFromId());
            exportEdge.setToId(edge.getToId());
            exportEdge.setFromLevel(fromLevel);
            exportEdge.setToLevel(toLevel);
            exportEdge.setRelationKind(intra ? "INTRA_LEVEL" : "INTER_LEVEL");
            exportEdge.setProperties(edge.getProperties() == null ? Collections.emptyMap() : edge.getProperties());
            export.getEdges().add(exportEdge);
        }

        return export;
    }

    private OntologyNode toNode(Record record) {
        OntologyNode node = new OntologyNode();
        node.setId(record.get("nodeId").asString(""));
        node.setLevel(record.get("level").asString(""));
        node.setName(record.get("name").asString(""));
        node.setLabels(record.get("labels").isNull() ? Collections.emptyList() : record.get("labels").asList(v -> v.asString("")));
        node.setAttributes(readMap(record, "attributesJson", "legacyAttributes"));
        node.setChunkId(record.get("chunkId").isNull() ? null : record.get("chunkId").asString());
        return node;
    }

    private OntologyEdge toEdge(Record record) {
        OntologyEdge edge = new OntologyEdge();
        edge.setId(record.get("edgeId").asString(""));
        edge.setType(record.get("type").asString(""));
        edge.setFromId(record.get("fromId").asString(""));
        edge.setToId(record.get("toId").asString(""));
        edge.setProperties(readMap(record, "propertiesJson", "legacyProperties"));
        return edge;
    }

    private String toJson(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Collections.emptyMap() : value);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize Neo4j payload", e);
        }
    }

    private Map<String, Object> readMap(Record record, String jsonField, String legacyField) {
        if (record.containsKey(jsonField) && !record.get(jsonField).isNull()) {
            String json = record.get(jsonField).asString("");
            if (!json.isBlank()) {
                try {
                    return objectMapper.readValue(json, MAP_TYPE);
                } catch (Exception e) {
                    throw new IllegalStateException("Failed to parse Neo4j payload", e);
                }
            }
        }
        if (record.containsKey(legacyField) && !record.get(legacyField).isNull()) {
            return record.get(legacyField).asMap();
        }
        return Collections.emptyMap();
    }

    private int toZLevel(String level) {
        if ("L0".equalsIgnoreCase(level)) {
            return 3;
        }
        if ("L1".equalsIgnoreCase(level)) {
            return 2;
        }
        if ("L2".equalsIgnoreCase(level)) {
            return 1;
        }
        return 0;
    }

    private String sanitizeRelationshipType(String rawType) {
        String type = Objects.toString(rawType, "RELATED_TO").toUpperCase();
        type = type.replaceAll("[^A-Z0-9_]", "_");
        if (type.isBlank()) {
            return "RELATED_TO";
        }
        if (Character.isDigit(type.charAt(0))) {
            return "R_" + type;
        }
        return type;
    }

    private void ensureDriver() {
        if (driver == null) {
            throw new IllegalStateException("Neo4j driver is not configured");
        }
    }
}