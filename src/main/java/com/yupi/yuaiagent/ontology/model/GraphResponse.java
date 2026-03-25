package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

import java.util.List;

/**
 * 图谱响应
 */
@Data
public class GraphResponse {
    private List<OntologyNode> nodes;
    private List<OntologyEdge> edges;
}
