package com.yupi.yuaiagent.ontology.controller;

import com.yupi.yuaiagent.ontology.model.ArbitratorQueryRequest;
import com.yupi.yuaiagent.ontology.model.ArbitratorQueryResponse;
import com.yupi.yuaiagent.ontology.model.Chunk;
import com.yupi.yuaiagent.ontology.model.ChunkIndexRequest;
import com.yupi.yuaiagent.ontology.model.GraphResponse;
import com.yupi.yuaiagent.ontology.model.PhysicsCheckRequest;
import com.yupi.yuaiagent.ontology.model.PhysicsCheckResponse;
import com.yupi.yuaiagent.ontology.model.RagSearchRequest;
import com.yupi.yuaiagent.ontology.model.RagSearchResponse;
import com.yupi.yuaiagent.ontology.service.GraphQueryService;
import com.yupi.yuaiagent.ontology.service.PhysicsLogicService;
import com.yupi.yuaiagent.ontology.store.InMemoryGraphStore;
import com.yupi.yuaiagent.ontology.store.InMemoryVectorStore;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Tool APIs for RAG search, graph queries, and rule checks.
 */
@RestController
@RequestMapping("/ontology")
public class OntologyToolController {
    private final InMemoryVectorStore vectorStore;
    private final InMemoryGraphStore graphStore;
    private final GraphQueryService graphQueryService;
    private final PhysicsLogicService physicsLogicService;

    public OntologyToolController(InMemoryVectorStore vectorStore,
                                  InMemoryGraphStore graphStore,
                                  GraphQueryService graphQueryService,
                                  PhysicsLogicService physicsLogicService) {
        this.vectorStore = vectorStore;
        this.graphStore = graphStore;
        this.graphQueryService = graphQueryService;
        this.physicsLogicService = physicsLogicService;
    }

    /**
     * Search similar chunks from the in-memory vector store.
     */
    @PostMapping("/rag/search")
    public RagSearchResponse ragSearch(@RequestBody RagSearchRequest request) {
        int topK = request.getTopK() == null ? 6 : request.getTopK();
        List<Chunk> chunks = vectorStore.search(request.getQuery(), topK);
        RagSearchResponse response = new RagSearchResponse();
        response.setChunks(chunks);
        return response;
    }

    /**
     * Index chunks into the in-memory vector store.
     */
    @PostMapping("/chunks/index")
    public void indexChunks(@RequestBody ChunkIndexRequest request) {
        if (request == null || request.getChunks() == null) {
            return;
        }
        vectorStore.indexChunks(request.getChunks());
    }

    /**
     * Query graph data using a simple template-based API.
     */
    @PostMapping("/arbitrator/query")
    public ArbitratorQueryResponse arbitratorQuery(@RequestBody ArbitratorQueryRequest request) {
        String template = request.getTemplate();
        if ("L3_CONNECTS".equalsIgnoreCase(template)) {
            GraphResponse graph = graphQueryService.getL3Graph();
            ArbitratorQueryResponse response = new ArbitratorQueryResponse();
            response.setNodes(graph.getNodes());
            response.setEdges(graph.getEdges());
            return response;
        }
        if ("TRACE".equalsIgnoreCase(template)) {
            Object l3Id = request.getParams() == null ? null : request.getParams().get("l3Id");
            GraphResponse graph = graphQueryService.getTraceGraph(String.valueOf(l3Id));
            ArbitratorQueryResponse response = new ArbitratorQueryResponse();
            response.setNodes(graph.getNodes());
            response.setEdges(graph.getEdges());
            return response;
        }
        ArbitratorQueryResponse response = new ArbitratorQueryResponse();
        response.setNodes(graphStore.listNodes());
        response.setEdges(graphStore.listEdges());
        return response;
    }

    /**
     * Run basic physics or rule checks.
     */
    @PostMapping("/arbitrator/physics-check")
    public PhysicsCheckResponse physicsCheck(@RequestBody PhysicsCheckRequest request) {
        return physicsLogicService.check(request.getConstraints());
    }
}
