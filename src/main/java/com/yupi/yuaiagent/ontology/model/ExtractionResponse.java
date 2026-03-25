package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * Extraction result payload.
 */
@Data
public class ExtractionResponse {
    /** Extracted nodes. */
    private List<OntologyNode> nodes;
    /** Extracted edges. */
    private List<OntologyEdge> edges;
    /** Optional arbitration payload. */
    private Map<String, Object> arbitration;
    /** Raw model output for debugging. */
    private Map<String, Object> raw;
}
