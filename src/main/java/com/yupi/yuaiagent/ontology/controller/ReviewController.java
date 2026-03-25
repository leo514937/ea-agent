package com.yupi.yuaiagent.ontology.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * Placeholder review APIs.
 */
@RestController
@RequestMapping("/review")
public class ReviewController {

    /**
     * Get pending review items.
     */
    @PostMapping("/pending")
    public Map<String, Object> pending() {
        Map<String, Object> response = new HashMap<>();
        response.put("items", new Object[0]);
        response.put("message", "暂无评审数据");
        return response;
    }

    /**
     * Get diff results.
     */
    @PostMapping("/diff")
    public Map<String, Object> diff() {
        Map<String, Object> response = new HashMap<>();
        response.put("diff", new Object[0]);
        response.put("message", "暂无差分数据");
        return response;
    }
}
