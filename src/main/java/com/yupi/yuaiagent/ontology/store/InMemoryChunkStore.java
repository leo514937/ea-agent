package com.yupi.yuaiagent.ontology.store;

import com.yupi.yuaiagent.ontology.config.OntologyProperties;
import com.yupi.yuaiagent.ontology.model.Chunk;
import com.yupi.yuaiagent.ontology.util.JsonFileStore;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * In-memory chunk store with async persistence.
 */
@Slf4j
@Service
public class InMemoryChunkStore {
    private final Map<String, Chunk> chunkMap = new ConcurrentHashMap<>();
    private final JsonFileStore fileStore = new JsonFileStore();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();
    private final OntologyProperties properties;
    private ScheduledFuture<?> pendingFlush;

    public InMemoryChunkStore(OntologyProperties properties) {
        this.properties = properties;
    }

    /**
     * Load chunks from disk on startup.
     */
    @PostConstruct
    public void load() {
        try {
            File file = getChunkFile();
            Chunk[] chunks = fileStore.read(file, Chunk[].class);
            if (chunks != null) {
                for (Chunk chunk : chunks) {
                    if (chunk != null && chunk.getId() != null) {
                        chunkMap.put(chunk.getId(), chunk);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to load chunks from disk", e);
        }
    }

    /**
     * Insert or update one chunk.
     */
    public void upsert(Chunk chunk) {
        if (chunk == null || chunk.getId() == null) {
            return;
        }
        chunkMap.put(chunk.getId(), chunk);
        scheduleFlush();
    }

    /**
     * Insert or update chunks.
     */
    public void upsertAll(List<Chunk> chunks) {
        if (chunks == null) {
            return;
        }
        for (Chunk chunk : chunks) {
            if (chunk != null && chunk.getId() != null) {
                chunkMap.put(chunk.getId(), chunk);
            }
        }
        scheduleFlush();
    }

    /**
     * Remove one chunk by id.
     */
    public boolean remove(String chunkId) {
        if (chunkId == null || chunkId.isBlank()) {
            return false;
        }
        Chunk removed = chunkMap.remove(chunkId);
        if (removed != null) {
            scheduleFlush();
            return true;
        }
        return false;
    }

    /**
     * Get one chunk by id.
     */
    public Chunk get(String id) {
        return chunkMap.get(id);
    }

    /**
     * List all chunks.
     */
    public List<Chunk> listAll() {
        return new ArrayList<>(chunkMap.values());
    }

    private void scheduleFlush() {
        if (pendingFlush != null && !pendingFlush.isDone()) {
            pendingFlush.cancel(false);
        }
        pendingFlush = scheduler.schedule(this::flushToDisk, 1, TimeUnit.SECONDS);
    }

    private void flushToDisk() {
        try {
            List<Chunk> chunks = listAll();
            fileStore.write(getChunkFile(), chunks);
        } catch (Exception e) {
            log.warn("Failed to persist chunks to disk", e);
        }
    }

    private File getChunkFile() {
        return new File(properties.getStoragePath(), "chunks.json");
    }
}
