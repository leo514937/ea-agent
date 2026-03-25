package com.yupi.yuaiagent.ontology.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "neo4j")
public class Neo4jProperties {
    private String uri = "bolt://localhost:7687";
    private String username = "neo4j";
    private String password = "password";
}