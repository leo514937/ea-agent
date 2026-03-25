package com.yupi.yuaiagent.ontology.controller;

import com.yupi.yuaiagent.ontology.model.ExtractionRecord;
import com.yupi.yuaiagent.ontology.model.ExtractionRecordSummary;
import com.yupi.yuaiagent.ontology.model.ExtractionRequest;
import com.yupi.yuaiagent.ontology.model.ExtractionTaskStartResponse;
import com.yupi.yuaiagent.ontology.model.ExtractionTaskStopResponse;
import com.yupi.yuaiagent.ontology.service.ExtractionTaskService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Task-based ontology extraction APIs.
 */
@RestController
@RequestMapping("/ontology")
public class OntologyController {
    private final ExtractionTaskService extractionTaskService;

    public OntologyController(ExtractionTaskService extractionTaskService) {
        this.extractionTaskService = extractionTaskService;
    }

    @PostMapping("/extractions/start")
    public ExtractionTaskStartResponse start(@RequestBody ExtractionRequest request) {
        try {
            return extractionTaskService.start(request);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
    }

    @GetMapping(value = "/extractions/{taskId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable String taskId) {
        try {
            return extractionTaskService.stream(taskId);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage(), e);
        }
    }

    @PostMapping("/extractions/{taskId}/stop")
    public ExtractionTaskStopResponse stop(@PathVariable String taskId) {
        return extractionTaskService.stop(taskId);
    }

    @PostMapping("/extractions/{recordId}/refresh")
    public ExtractionTaskStartResponse refresh(@PathVariable String recordId) {
        try {
            return extractionTaskService.refresh(recordId);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, e.getMessage(), e);
        }
    }

    @GetMapping("/extractions/records")
    public List<ExtractionRecordSummary> listRecords() {
        return extractionTaskService.listRecords();
    }

    @GetMapping("/extractions/records/{recordId}")
    public ExtractionRecord getRecord(@PathVariable String recordId) {
        ExtractionRecord record = extractionTaskService.getRecord(recordId);
        if (record == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Record not found: " + recordId);
        }
        return record;
    }

    @DeleteMapping("/extractions/records/{recordId}")
    public Map<String, Object> deleteRecord(@PathVariable String recordId) {
        boolean deleted = extractionTaskService.deleteRecord(recordId);
        if (!deleted) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Record not found: " + recordId);
        }
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("recordId", recordId);
        response.put("deleted", true);
        return response;
    }
}