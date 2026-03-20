package com.example.ragagent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Ollama本地模型配置类
 */
@Data
@Component
@ConfigurationProperties(prefix = "llm.ollama")
public class OllamaConfig {
    /** Ollama服务地址（默认http://localhost:11434） */
    private String baseUrl = "http://localhost:11434";
    /** 本地模型名（如qwen:7b/llama3:8b） */
    private String modelName;
    /** 调用超时时间（毫秒） */
    private int timeout = 60000;
}
