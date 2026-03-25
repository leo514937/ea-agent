package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
public class ExtractionRecord {
    private String recordId;
    private String taskId;
    private String parentRecordId;
    private String content;
    private String documentId;
    private Map<String, Object> params = new LinkedHashMap<>();

    private ExtractionRecordStatus status = ExtractionRecordStatus.PENDING;
    private long createdAt;
    private long updatedAt;
    private String errorMessage;

    private Map<String, Object> stageResults = new LinkedHashMap<>();

    private List<OntologyNode> nodes = new ArrayList<>();
    private List<OntologyEdge> edges = new ArrayList<>();
    private Map<String, Object> arbitration = new LinkedHashMap<>();
    private Map<String, Object> raw = new LinkedHashMap<>();

    private Map<String, List<OntologyNode>> layers = new LinkedHashMap<>();
    private List<OntologyEdge> interLevelEdges = new ArrayList<>();
    private List<OntologyEdge> intraLevelEdges = new ArrayList<>();
}