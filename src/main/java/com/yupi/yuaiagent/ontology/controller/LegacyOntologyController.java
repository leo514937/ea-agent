package com.yupi.yuaiagent.ontology.controller;

import com.yupi.yuaiagent.ontology.model.ExtractionRequest;
import com.yupi.yuaiagent.ontology.model.ExtractionResponse;
import com.yupi.yuaiagent.ontology.model.ExtractionTaskStartResponse;
import com.yupi.yuaiagent.ontology.service.ExtractionTaskService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/ontology")
public class LegacyOntologyController {
    private final ExtractionTaskService extractionTaskService;

    public LegacyOntologyController(ExtractionTaskService extractionTaskService) {
        this.extractionTaskService = extractionTaskService;
    }

    @PostMapping("/extract")
    public ExtractionResponse extract(@RequestBody ExtractionRequest request) {
        try {
            return extractionTaskService.extractSync(request);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, e.getMessage(), e);
        }
    }

    @PostMapping(value = "/extract/sse", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter extractSse(@RequestBody ExtractionRequest request) {
        try {
            ExtractionTaskStartResponse task = extractionTaskService.start(request);
            return extractionTaskService.streamLegacy(task.getTaskId());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
    }
}