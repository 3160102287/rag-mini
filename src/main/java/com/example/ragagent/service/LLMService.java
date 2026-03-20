package com.example.ragagent.service;

/**
 * 大模型通用接口（统一云端/本地调用）
 */
public interface LLMService {
    /**
     * 生成回答
     * @param prompt 提示词（上下文+问题）
     * @return 模型回答
     */
    String generateAnswer(String prompt);
}
