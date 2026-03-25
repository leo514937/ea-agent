package com.yupi.yuaiagent.ontology.model;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ExtractionTaskStartResponse {
    private String taskId;
    private String recordId;
}