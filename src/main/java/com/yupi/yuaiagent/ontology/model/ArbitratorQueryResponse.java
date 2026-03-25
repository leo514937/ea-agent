package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

import java.util.List;

/**
 * Response for template-based graph queries.
 */
@Data
public class ArbitratorQueryResponse {
    private List<OntologyNode> nodes;
    private List<OntologyEdge> edges;
}
