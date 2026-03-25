package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

import java.util.Map;

/**
 * Request for template-based graph queries.
 */
@Data
public class ArbitratorQueryRequest {
    /** Template name such as L3_CONNECTS or TRACE. */
    private String template;
    /** Query parameters. */
    private Map<String, Object> params;
}
