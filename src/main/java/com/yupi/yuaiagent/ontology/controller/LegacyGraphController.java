package com.yupi.yuaiagent.ontology.controller;

import com.yupi.yuaiagent.ontology.model.Chunk;
import com.yupi.yuaiagent.ontology.model.GraphResponse;
import com.yupi.yuaiagent.ontology.model.OntologyNode;
import com.yupi.yuaiagent.ontology.service.GraphQueryService;
import com.yupi.yuaiagent.ontology.store.InMemoryChunkStore;
import com.yupi.yuaiagent.ontology.store.InMemoryGraphStore;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/graph")
public class LegacyGraphController {
    private final GraphQueryService graphQueryService;
    private final InMemoryGraphStore graphStore;
    private final InMemoryChunkStore chunkStore;

    public LegacyGraphController(GraphQueryService graphQueryService,
                                 InMemoryGraphStore graphStore,
                                 InMemoryChunkStore chunkStore) {
        this.graphQueryService = graphQueryService;
        this.graphStore = graphStore;
        this.chunkStore = chunkStore;
    }

    @GetMapping("/l3")
    public GraphResponse l3Graph() {
        return graphQueryService.getL3Graph();
    }

    @GetMapping("/node/{nodeId}")
    public OntologyNode node(@PathVariable String nodeId) {
        OntologyNode node = graphStore.getNode(nodeId);
        if (node == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Node not found: " + nodeId);
        }
        return node;
    }

    @GetMapping("/chunk/{chunkId}")
    public Chunk chunk(@PathVariable String chunkId) {
        Chunk chunk = chunkStore.get(chunkId);
        if (chunk == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Chunk not found: " + chunkId);
        }
        return chunk;
    }

    @GetMapping("/trace/{nodeId}")
    public GraphResponse trace(@PathVariable String nodeId) {
        if (!graphStore.hasNode(nodeId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Node not found: " + nodeId);
        }
        return graphQueryService.getTraceGraph(nodeId);
    }
}