package com.yupi.yuaiagent.ontology.service;

import com.yupi.yuaiagent.ontology.model.GraphResponse;
import com.yupi.yuaiagent.ontology.model.OntologyEdge;
import com.yupi.yuaiagent.ontology.model.OntologyNode;
import com.yupi.yuaiagent.ontology.store.InMemoryGraphStore;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 图谱查询服务（内存版）
 */
@Service
public class GraphQueryService {
    private final InMemoryGraphStore graphStore;

    public GraphQueryService(InMemoryGraphStore graphStore) {
        this.graphStore = graphStore;
    }

    /**
     * L3 实体 CONNECTS_TO 关系图
     */
    public GraphResponse getL3Graph() {
        List<OntologyNode> nodes = graphStore.listNodes().stream()
                .filter(node -> "L3".equalsIgnoreCase(node.getLevel()))
                .collect(Collectors.toList());
        Set<String> l3Ids = nodes.stream().map(OntologyNode::getId).collect(Collectors.toSet());
        List<OntologyEdge> edges = graphStore.listEdges().stream()
                .filter(edge -> "CONNECTS_TO".equalsIgnoreCase(edge.getType()))
                .filter(edge -> l3Ids.contains(edge.getFromId()) && l3Ids.contains(edge.getToId()))
                .collect(Collectors.toList());
        GraphResponse response = new GraphResponse();
        response.setNodes(nodes);
        response.setEdges(edges);
        return response;
    }

    /**
     * 溯源链路（L3 -> L2 -> L1 -> L0，深度 3）
     */
    public GraphResponse getTraceGraph(String l3Id) {
        List<OntologyEdge> edges = graphStore.listEdges();
        Set<String> visited = new HashSet<>();
        Queue<String> queue = new ArrayDeque<>();
        List<OntologyEdge> hitEdges = new ArrayList<>();

        queue.add(l3Id);
        visited.add(l3Id);
        int depth = 0;
        while (!queue.isEmpty() && depth < 3) {
            int size = queue.size();
            for (int i = 0; i < size; i++) {
                String current = queue.poll();
                for (OntologyEdge edge : edges) {
                    if (current.equals(edge.getFromId())) {
                        hitEdges.add(edge);
                        if (visited.add(edge.getToId())) {
                            queue.add(edge.getToId());
                        }
                    }
                }
            }
            depth++;
        }

        Set<String> nodeIds = new HashSet<>();
        nodeIds.add(l3Id);
        for (OntologyEdge edge : hitEdges) {
            nodeIds.add(edge.getFromId());
            nodeIds.add(edge.getToId());
        }
        List<OntologyNode> nodes = graphStore.listNodes().stream()
                .filter(node -> nodeIds.contains(node.getId()))
                .collect(Collectors.toList());

        GraphResponse response = new GraphResponse();
        response.setNodes(nodes);
        response.setEdges(hitEdges);
        return response;
    }
}
