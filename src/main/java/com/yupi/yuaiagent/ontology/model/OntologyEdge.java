package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

import java.util.Map;

/**
 * Graph edge between ontology nodes.
 */
@Data
public class OntologyEdge {
    /** Edge unique ID. */
    private String id;
    /** Relation type such as CONNECTS_TO or INSTANCE_OF. */
    private String type;
    /** Source node ID. */
    private String fromId;
    /** Target node ID. */
    private String toId;
    /** Edge properties. */
    private Map<String, Object> properties;
}
