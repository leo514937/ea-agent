package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

import java.util.Map;

/**
 * Request payload for rule or physics checks.
 */
@Data
public class PhysicsCheckRequest {
    /** Constraint payload. */
    private Map<String, Object> constraints;
}
