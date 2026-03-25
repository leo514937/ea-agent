package com.yupi.yuaiagent.ontology.store;

import com.yupi.yuaiagent.ontology.model.Chunk;
import com.yupi.yuaiagent.ontology.service.EmbeddingService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * In-memory vector index.
 */
@Slf4j
@Service
public class InMemoryVectorStore {
    private final Map<String, List<Double>> vectorMap = new ConcurrentHashMap<>();
    private final EmbeddingService embeddingService;
    private final InMemoryChunkStore chunkStore;

    public InMemoryVectorStore(EmbeddingService embeddingService, InMemoryChunkStore chunkStore) {
        this.embeddingService = embeddingService;
        this.chunkStore = chunkStore;
    }

    /**
     * Rebuild index from chunk store on startup.
     */
    @PostConstruct
    public void rebuildIndex() {
        List<Chunk> chunks = chunkStore.listAll();
        indexChunks(chunks);
    }

    /**
     * Index chunks to vectors.
     */
    public void indexChunks(List<Chunk> chunks) {
        if (chunks == null) {
            return;
        }
        for (Chunk chunk : chunks) {
            if (chunk == null || chunk.getId() == null) {
                continue;
            }
            List<Double> vector = embeddingService.embed(chunk.getText());
            vectorMap.put(chunk.getId(), vector);
        }
        chunkStore.upsertAll(chunks);
    }

    /**
     * Remove one indexed chunk by id from both vector index and chunk store.
     */
    public void removeByChunkId(String chunkId) {
        if (chunkId == null || chunkId.isBlank()) {
            return;
        }
        vectorMap.remove(chunkId);
        chunkStore.remove(chunkId);
    }

    /**
     * Vector search chunks.
     */
    public List<Chunk> search(String query, int topK) {
        if (vectorMap.isEmpty()) {
            return new ArrayList<>();
        }
        List<Double> queryVector = embeddingService.embed(query);
        return vectorMap.entrySet().stream()
                .sorted(Comparator.comparingDouble(entry -> -cosine(queryVector, entry.getValue())))
                .limit(Math.max(topK, 1))
                .map(entry -> chunkStore.get(entry.getKey()))
                .filter(chunk -> chunk != null)
                .collect(Collectors.toList());
    }

    private double cosine(List<Double> a, List<Double> b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) {
            return 0.0;
        }
        int size = Math.min(a.size(), b.size());
        double dot = 0.0;
        double normA = 0.0;
        double normB = 0.0;
        for (int i = 0; i < size; i++) {
            double va = a.get(i);
            double vb = b.get(i);
            dot += va * vb;
            normA += va * va;
            normB += vb * vb;
        }
        if (normA == 0 || normB == 0) {
            return 0.0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }
}
