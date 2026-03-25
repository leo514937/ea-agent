package com.yupi.yuaiagent.ontology.service;

import java.util.List;

/**
 * Embedding 服务接口
 */
public interface EmbeddingService {
    /**
     * 生成向量
     */
    List<Double> embed(String text);
}
