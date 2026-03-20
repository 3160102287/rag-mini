package com.example.ragagent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Milvus向量库配置类
 */
@Data
@Component
@ConfigurationProperties(prefix = "milvus")
public class MilvusConfig {
    /** Milvus服务地址（如http://localhost:19530） */
    private String uri;
    /** 向量集合名称 */
    private String collectionName;
    /** 向量维度（默认768） */
    private int vectorDimension = 768;
}
