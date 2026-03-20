package com.example.ragagent.factory;

import com.example.ragagent.service.LLMService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 大模型工厂类（根据配置自动切换阿里云/Ollama）
 */
@Component
@RequiredArgsConstructor
public class LLMFactory {
    // 注入所有实现LLMService的Bean
    private final Map<String, LLMService> llmServiceMap;
    // 从配置文件读取切换类型（aliyun/ollama）
    @Value("${llm.type}")
    private String llmType;

    /**
     * 获取当前配置的大模型实现
     */
    public LLMService getLLMService() {
        String beanName;
        switch (llmType.toLowerCase()) {
            case "aliyun":
                beanName = "aliyunLLMService";
                break;
            case "ollama":
                beanName = "ollamaLLMService";
                break;
            default:
                throw new RuntimeException("不支持的大模型类型：" + llmType + "，仅支持aliyun/ollama");
        }

        LLMService llmService = llmServiceMap.get(beanName);
        if (llmService == null) {
            throw new RuntimeException("未找到大模型实现类：" + beanName);
        }
        return llmService;
    }
}