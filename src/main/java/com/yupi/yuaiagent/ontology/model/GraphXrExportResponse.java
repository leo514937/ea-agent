package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class GraphXrExportResponse {
    private String recordId;
    private List<GraphXrNode> nodes = new ArrayList<>();
    private List<GraphXrEdge> edges = new ArrayList<>();

    @Data
    public static class GraphXrNode {
        private String id;
        private String level;
        private int zLevel;
        private String name;
        private List<String> labels = new ArrayList<>();
        private Map<String, Object> attributes = new LinkedHashMap<>();
        private String chunkId;
    }

    @Data
    public static class GraphXrEdge {
        private String id;
        private String type;
        private String fromId;
        private String toId;
        private String fromLevel;
        private String toLevel;
        private String relationKind;
        private Map<String, Object> properties = new LinkedHashMap<>();
    }
}