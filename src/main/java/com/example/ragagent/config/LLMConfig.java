package com.example.ragagent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 阿里云千问配置类
 */
@Data
@Component
@ConfigurationProperties(prefix = "llm.aliyun")
public class LLMConfig {
    /** 千问API-KEY（从阿里云百炼控制台获取） */
    private String apiKey;
    /** 模型名称（qwen-plus/qwen-turbo/qwen-max） */
    private String modelName = "qwen-plus";
    /** API调用超时时间（毫秒） */
    private int timeout = 30000;
}