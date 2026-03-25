package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

import java.util.List;

/**
 * Response payload for RAG search.
 */
@Data
public class RagSearchResponse {
    /** Matched chunks. */
    private List<Chunk> chunks;
}
