package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

/**
 * Request payload for RAG search.
 */
@Data
public class RagSearchRequest {
    /** Search query text. */
    private String query;
    /** Optional TopK value. */
    private Integer topK;
}
