package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

import java.util.List;

/**
 * Response for rule or physics checks.
 */
@Data
public class PhysicsCheckResponse {
    /** Whether the check passed. */
    private boolean passed;
    /** List of issues. */
    private List<String> issues;
}
