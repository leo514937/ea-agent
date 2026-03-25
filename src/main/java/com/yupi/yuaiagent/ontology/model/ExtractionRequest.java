package com.yupi.yuaiagent.ontology.model;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Extraction request payload.
 */
@Data
public class ExtractionRequest {
    /** Raw document content. */
    private String content;

    /** Optional document id. */
    private String documentId;

    /** Additional params, normalized to empty map when null. */
    @JsonSetter(nulls = Nulls.AS_EMPTY)
    private Map<String, Object> params = new LinkedHashMap<>();
}
