package com.yupi.yuaiagent.ontology.model;

import lombok.Data;

import java.util.List;

/**
 * 文本分块索引请求
 */
@Data
public class ChunkIndexRequest {
    private List<Chunk> chunks;
}
