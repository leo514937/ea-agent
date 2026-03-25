package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

import java.util.Map;

/**
 * Text chunk used by RAG and traceability features.
 */
@Data
public class Chunk {
    /** Chunk unique ID. */
    private String id;
    /** Raw text content. */
    private String text;
    /** Metadata such as source or page number. */
    private Map<String, Object> metadata;
}
