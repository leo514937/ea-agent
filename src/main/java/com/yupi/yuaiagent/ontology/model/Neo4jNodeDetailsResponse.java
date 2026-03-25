package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class Neo4jNodeDetailsResponse {
    private OntologyNode node;
    private List<OntologyEdge> incomingEdges = new ArrayList<>();
    private List<OntologyEdge> outgoingEdges = new ArrayList<>();
}