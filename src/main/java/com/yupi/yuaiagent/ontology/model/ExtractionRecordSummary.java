package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

@Data
public class ExtractionRecordSummary {
    private String recordId;
    private String taskId;
    private String parentRecordId;
    private String documentId;
    private String status;
    private long createdAt;
    private long updatedAt;
    private int nodeCount;
    private int edgeCount;
    private String errorMessage;
}