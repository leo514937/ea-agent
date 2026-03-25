package com.yupi.yuaiagent.ontology.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "ontology.extraction")
public class OntologyProperties {
    private int ragTopK = 6;
    private boolean ragEnabled = true;
    private boolean arbitratorEnabled = true;
    private String storagePath = "data";
    private String sidecarBaseUrl = "http://localhost:8128";
}
