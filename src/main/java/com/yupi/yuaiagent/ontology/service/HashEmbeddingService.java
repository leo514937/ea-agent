package com.yupi.yuaiagent.ontology.service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 简易哈希向量服务（无模型依赖） */
public class HashEmbeddingService implements EmbeddingService {
    private final int dimension;

    public HashEmbeddingService(int dimension) {
        this.dimension = dimension;
    }

    @Override
    public List<Double> embed(String text) {
        byte[] bytes = text == null ? new byte[0] : text.getBytes(StandardCharsets.UTF_8);
        List<Double> vector = new ArrayList<>(dimension);
        double[] temp = new double[dimension];
        for (int i = 0; i < bytes.length; i++) {
            int index = i % dimension;
            temp[index] += (bytes[i] & 0xFF) / 255.0;
        }
        for (double v : temp) {
            vector.add(v);
        }
        return vector;
    }
}

