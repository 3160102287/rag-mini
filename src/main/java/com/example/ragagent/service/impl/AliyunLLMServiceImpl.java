package com.example.ragagent.service.impl;

import com.example.ragagent.config.LLMConfig;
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
 * 阿里云千问实现类
 */
@Slf4j
@Service("aliyunLLMService")
@RequiredArgsConstructor
public class AliyunLLMServiceImpl implements LLMService {
    private final LLMConfig llmConfig;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public String generateAnswer(String prompt) {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(llmConfig.getTimeout(), TimeUnit.MILLISECONDS)
                .readTimeout(llmConfig.getTimeout(), TimeUnit.MILLISECONDS)
                .writeTimeout(llmConfig.getTimeout(), TimeUnit.MILLISECONDS)
                .build();

        Map<String, Object> requestBodyMap = new HashMap<>();
        requestBodyMap.put("model", llmConfig.getModelName());

        List<Map<String, String>> messages = new ArrayList<>();
        Map<String, String> userMessage = new HashMap<>();
        userMessage.put("role", "user");
        userMessage.put("content", prompt);
        messages.add(userMessage);
        requestBodyMap.put("messages", messages);

        requestBodyMap.put("temperature", 0.7);
        requestBodyMap.put("top_p", 0.8);
        requestBodyMap.put("max_tokens", 2000);

        try {
            String requestBodyJson = objectMapper.writeValueAsString(requestBodyMap);
            Request request = new Request.Builder()
                    .url("https://dashscope.aliyuncs.com/api/v1/services/aigc/text-generation/generation")
                    .addHeader("Authorization", "Bearer " + llmConfig.getApiKey())
                    .addHeader("Content-Type", "application/json")
                    .post(RequestBody.create(
                            requestBodyJson,
                            MediaType.parse("application/json; charset=utf-8")
                    ))
                    .build();

            Response response = client.newCall(request).execute();
            if (!response.isSuccessful()) {
                throw new RuntimeException("千问API调用失败，状态码：" + response.code() +
                        "，响应信息：" + response.message());
            }

            String responseBody = Objects.requireNonNull(response.body()).string();
            Map<String, Object> responseMap = objectMapper.readValue(
                    responseBody,
                    new TypeReference<Map<String, Object>>() {}
            );
            Map<String, Object> outputMap = (Map<String, Object>) responseMap.get("output");
            String answer = (String) outputMap.get("text");

            log.info("千问API调用成功，回答长度：{}", answer.length());
            return answer;
        } catch (Exception e) {
            log.error("千问API调用异常", e);
            throw new RuntimeException("调用千问API失败：" + e.getMessage());
        }
    }
}
