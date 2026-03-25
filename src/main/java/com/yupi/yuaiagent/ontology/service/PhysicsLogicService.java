package com.yupi.yuaiagent.ontology.service;

import com.yupi.yuaiagent.ontology.model.PhysicsCheckResponse;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 物理逻辑校验（简化版）
 */
@Service
public class PhysicsLogicService {

    /**
     * 简单物理约束检查
     */
    public PhysicsCheckResponse check(Map<String, Object> constraints) {
        List<String> issues = new ArrayList<>();
        if (constraints == null || constraints.isEmpty()) {
            issues.add("缺少物理约束信息");
        } else {
            Object unit = constraints.get("unit");
            if (unit == null) {
                issues.add("缺少单位字段 unit");
            }
            Object value = constraints.get("value");
            if (value == null) {
                issues.add("缺少数值字段 value");
            }
        }
        PhysicsCheckResponse response = new PhysicsCheckResponse();
        response.setIssues(issues);
        response.setPassed(issues.isEmpty());
        return response;
    }
}
