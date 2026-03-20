package com.example.ragagent.config;

import io.milvus.client.MilvusServiceClient;
import io.milvus.param.ConnectParam;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Milvus客户端配置类
 */
@Configuration
@RequiredArgsConstructor
public class MilvusClientConfig {
    private final MilvusConfig milvusConfig;

    @Bean
    public MilvusServiceClient milvusServiceClient() {
        return new MilvusServiceClient(
                ConnectParam.newBuilder()
                        .withUri(milvusConfig.getUri())
                        .build()
        );
    }
}
