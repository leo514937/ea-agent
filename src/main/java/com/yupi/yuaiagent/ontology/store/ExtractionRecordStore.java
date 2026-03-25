package com.yupi.yuaiagent.ontology.store;

import com.yupi.yuaiagent.ontology.config.OntologyProperties;
import com.yupi.yuaiagent.ontology.model.ExtractionRecord;
import com.yupi.yuaiagent.ontology.model.ExtractionRecordSummary;
import com.yupi.yuaiagent.ontology.util.JsonFileStore;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class ExtractionRecordStore {
    private final OntologyProperties properties;
    private final JsonFileStore fileStore = new JsonFileStore();
    private final Map<String, ExtractionRecordSummary> indexMap = new ConcurrentHashMap<>();

    public ExtractionRecordStore(OntologyProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void loadIndex() {
        try {
            File file = getIndexFile();
            ExtractionRecordSummary[] summaries = fileStore.read(file, ExtractionRecordSummary[].class);
            if (summaries == null) {
                return;
            }
            for (ExtractionRecordSummary summary : summaries) {
                if (summary != null && summary.getRecordId() != null) {
                    indexMap.put(summary.getRecordId(), summary);
                }
            }
        } catch (Exception e) {
            log.warn("Failed to load extraction index", e);
        }
    }

    public synchronized void saveRecord(ExtractionRecord record) {
        if (record == null || record.getRecordId() == null || record.getRecordId().isBlank()) {
            return;
        }
        try {
            fileStore.write(getRecordFile(record.getRecordId()), record);
            indexMap.put(record.getRecordId(), toSummary(record));
            flushIndex();
        } catch (Exception e) {
            log.warn("Failed to save extraction record {}", record.getRecordId(), e);
        }
    }

    public ExtractionRecord getRecord(String recordId) {
        if (recordId == null || recordId.isBlank()) {
            return null;
        }
        try {
            return fileStore.read(getRecordFile(recordId), ExtractionRecord.class);
        } catch (Exception e) {
            log.warn("Failed to load extraction record {}", recordId, e);
            return null;
        }
    }

    public List<ExtractionRecordSummary> listRecords() {
        return indexMap.values().stream()
                .sorted(Comparator.comparingLong(ExtractionRecordSummary::getUpdatedAt).reversed())
                .toList();
    }

    public synchronized boolean deleteRecord(String recordId) {
        if (recordId == null || recordId.isBlank()) {
            return false;
        }
        boolean deleted = false;
        File recordFile = getRecordFile(recordId);
        if (recordFile.exists()) {
            deleted = recordFile.delete();
        }
        if (indexMap.remove(recordId) != null) {
            deleted = true;
        }
        try {
            flushIndex();
        } catch (Exception e) {
            log.warn("Failed to flush extraction index after delete {}", recordId, e);
        }
        return deleted;
    }

    private void flushIndex() throws IOException {
        List<ExtractionRecordSummary> summaries = new ArrayList<>(indexMap.values());
        summaries.sort(Comparator.comparingLong(ExtractionRecordSummary::getUpdatedAt).reversed());
        fileStore.write(getIndexFile(), summaries);
    }

    private ExtractionRecordSummary toSummary(ExtractionRecord record) {
        ExtractionRecordSummary summary = new ExtractionRecordSummary();
        summary.setRecordId(record.getRecordId());
        summary.setTaskId(record.getTaskId());
        summary.setParentRecordId(record.getParentRecordId());
        summary.setDocumentId(record.getDocumentId());
        summary.setStatus(record.getStatus() == null ? null : record.getStatus().name());
        summary.setCreatedAt(record.getCreatedAt());
        summary.setUpdatedAt(record.getUpdatedAt());
        summary.setNodeCount(record.getNodes() == null ? 0 : record.getNodes().size());
        summary.setEdgeCount(record.getEdges() == null ? 0 : record.getEdges().size());
        summary.setErrorMessage(record.getErrorMessage());
        return summary;
    }

    private File getRootDir() {
        return new File(properties.getStoragePath(), "extractions");
    }

    private File getRecordFile(String recordId) {
        return new File(getRootDir(), recordId + ".json");
    }

    private File getIndexFile() {
        return new File(getRootDir(), "index.json");
    }
}