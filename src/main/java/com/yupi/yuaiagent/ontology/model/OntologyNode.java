package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * Unified graph node structure for L0-L3 entities.
 */
@Data
public class OntologyNode {
    /** Node unique ID. */
    private String id;
    /** Level such as L0, L1, L2, or L3. */
    private String level;
    /** Business labels for the node. */
    private List<String> labels;
    /** Display name. */
    private String name;
    /** Node attributes. */
    private Map<String, Object> attributes;
    /** Source chunk ID if available. */
    private String chunkId;
}
