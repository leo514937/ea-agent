package com.yupi.yuaiagent;

import com.yupi.yuaiagent.ontology.config.Neo4jProperties;
import com.yupi.yuaiagent.ontology.config.OntologyProperties;
import com.yupi.yuaiagent.ontology.config.OpenAiProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/**
 * Application entry point.
 */
@SpringBootApplication(exclude = {
        DataSourceAutoConfiguration.class
})
@EnableConfigurationProperties({OntologyProperties.class, OpenAiProperties.class, Neo4jProperties.class})
public class YuAiAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(YuAiAgentApplication.class, args);
    }

}