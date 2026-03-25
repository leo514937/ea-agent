package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

import java.util.List;

/**
 * 图谱快照（用于持久化）
 */
@Data
public class GraphSnapshot {
    private List<OntologyNode> nodes;
    private List<OntologyEdge> edges;
}
