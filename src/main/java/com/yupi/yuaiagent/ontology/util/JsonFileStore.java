package com.yupi.yuaiagent.ontology.util;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.File;
import java.io.IOException;

/**
 * JSON 文件读写工具
 */
public class JsonFileStore {
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 读取 JSON 文件
     */
    public <T> T read(File file, Class<T> clazz) throws IOException {
        if (!file.exists()) {
            return null;
        }
        return objectMapper.readValue(file, clazz);
    }

    /**
     * 写入 JSON 文件
     */
    public void write(File file, Object data) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        objectMapper.writerWithDefaultPrettyPrinter().writeValue(file, data);
    }
}
