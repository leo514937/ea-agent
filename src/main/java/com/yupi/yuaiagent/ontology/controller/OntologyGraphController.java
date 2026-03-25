package com.yupi.yuaiagent.ontology.controller;

import com.yupi.yuaiagent.ontology.model.ExtractionRecord;
import com.yupi.yuaiagent.ontology.model.ExtractionRecordStatus;
import com.yupi.yuaiagent.ontology.model.GraphGenerateRequest;
import com.yupi.yuaiagent.ontology.model.GraphResponse;
import com.yupi.yuaiagent.ontology.model.GraphXrExportResponse;
import com.yupi.yuaiagent.ontology.model.Neo4jNodeDetailsResponse;
import com.yupi.yuaiagent.ontology.service.ExtractionTaskService;
import com.yupi.yuaiagent.ontology.service.Neo4jGraphService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/ontology/graphs")
public class OntologyGraphController {
    private final ExtractionTaskService extractionTaskService;
    private final Neo4jGraphService neo4jGraphService;

    public OntologyGraphController(ExtractionTaskService extractionTaskService,
                                   Neo4jGraphService neo4jGraphService) {
        this.extractionTaskService = extractionTaskService;
        this.neo4jGraphService = neo4jGraphService;
    }

    @PostMapping("/neo4j/generate")
    public Map<String, Object> generate(@RequestBody GraphGenerateRequest request) {
        if (request == null || request.getRecordId() == null || request.getRecordId().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "recordId is required");
        }

        ExtractionRecord record = extractionTaskService.getRecord(request.getRecordId());
        if (record == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Record not found: " + request.getRecordId());
        }
        if (record.getStatus() != ExtractionRecordStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Record is not completed: " + request.getRecordId());
        }

        neo4jGraphService.generateGraph(request.getRecordId(), record);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("recordId", request.getRecordId());
        response.put("generated", true);
        response.put("nodeCount", record.getNodes() == null ? 0 : record.getNodes().size());
        response.put("edgeCount", record.getEdges() == null ? 0 : record.getEdges().size());
        return response;
    }

    @GetMapping("/neo4j/{recordId}")
    public GraphResponse graph(@PathVariable String recordId) {
        return neo4jGraphService.queryGraph(recordId);
    }

    @GetMapping("/neo4j/{recordId}/nodes/{nodeId}")
    public Neo4jNodeDetailsResponse node(@PathVariable String recordId, @PathVariable String nodeId) {
        Neo4jNodeDetailsResponse details = neo4jGraphService.queryNodeDetails(recordId, nodeId);
        if (details == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Node not found: " + nodeId);
        }
        return details;
    }

    @GetMapping("/graphxr/{recordId}/export")
    public GraphXrExportResponse exportGraphXr(@PathVariable String recordId) {
        return neo4jGraphService.exportGraphXr(recordId);
    }
}