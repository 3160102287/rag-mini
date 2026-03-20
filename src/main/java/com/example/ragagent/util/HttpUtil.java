package com.example.ragagent.util;

import okhttp3.*;

import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 极简HTTP工具类
 */
public class HttpUtil {
    private static final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build();

    /**
     * POST请求
     * @param url 请求地址
     * @param body 请求体
     * @param headers 请求头（可选，键值对）
     * @return 响应字符串
     */
    public static String post(String url, RequestBody body, String... headers) {
        Request.Builder builder = new Request.Builder().url(url).post(body);
        // 添加请求头
        for (int i = 0; i < headers.length; i += 2) {
            builder.addHeader(headers[i], headers[i + 1]);
        }
        Request request = builder.build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new RuntimeException("请求失败：" + response.code() + " " + response.message());
            }
            return response.body().string();
        } catch (Exception e) {
            throw new RuntimeException("HTTP请求异常", e);
        }
    }
}