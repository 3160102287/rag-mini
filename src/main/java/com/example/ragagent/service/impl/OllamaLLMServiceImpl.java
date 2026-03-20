package com.example.ragagent.service.impl;

import com.example.ragagent.config.OllamaConfig;
import com.example.ragagent.service.LLMService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import okhttp3.*;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Ollama本地模型实现类
 */
@Slf4j
@Service("ollamaLLMService")
@RequiredArgsConstructor
public class OllamaLLMServiceImpl implements LLMService {
    private final OllamaConfig ollamaConfig;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String generateAnswer(String prompt) {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(ollamaConfig.getTimeout(), TimeUnit.MILLISECONDS)
                .readTimeout(ollamaConfig.getTimeout(), TimeUnit.MILLISECONDS)
                .writeTimeout(ollamaConfig.getTimeout(), TimeUnit.MILLISECONDS)
                .build();

        Map<String, Object> requestBodyMap = new HashMap<>();
        requestBodyMap.put("model", ollamaConfig.getModelName());
        requestBodyMap.put("prompt", prompt);
        requestBodyMap.put("stream", false);
        requestBodyMap.put("temperature", 0.7);

        try {
            String requestBodyJson = objectMapper.writeValueAsString(requestBodyMap);
            Request request = new Request.Builder()
                    .url(ollamaConfig.getBaseUrl() + "/api/generate")
                    .addHeader("Content-Type", "application/json")
                    .post(RequestBody.create(
                            requestBodyJson,
                            MediaType.parse("application/json; charset=utf-8")
                    ))
                    .build();

            Response response = client.newCall(request).execute();
            if (!response.isSuccessful()) {
                throw new RuntimeException("Ollama调用失败，状态码：" + response.code() +
                        "，信息：" + response.message());
            }

            String responseBody = Objects.requireNonNull(response.body()).string();
            Map<String, Object> responseMap = objectMapper.readValue(
                    responseBody,
                    new TypeReference<Map<String, Object>>() {}
            );
            String answer = (String) responseMap.get("response");

            log.info("Ollama本地模型调用成功，回答长度：{}", answer.length());
            return answer;
        } catch (Exception e) {
            log.error("Ollama调用异常", e);
            throw new RuntimeException("调用本地Ollama模型失败：" + e.getMessage());
        }
    }
}
