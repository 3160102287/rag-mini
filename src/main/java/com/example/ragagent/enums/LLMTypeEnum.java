package com.example.ragagent.enums;

import lombok.Getter;

/**
 * 大模型类型枚举
 * 用于配置文件切换不同的大模型实现
 */
@Getter
public enum LLMTypeEnum {
    /**
     * 阿里云千问API
     */
    ALIYUN("aliyun", "阿里云千问API"),

    /**
     * 本地Ollama服务
     */
    OLLAMA("ollama", "本地Ollama服务");

    /**
     * 配置文件中的标识值
     */
    private final String value;

    /**
     * 描述信息
     */
    private final String desc;

    /**
     * 构造方法
     * @param value 标识值
     * @param desc 描述
     */
    LLMTypeEnum(String value, String desc) {
        this.value = value;
        this.desc = desc;
    }

    /**
     * 根据配置值获取枚举
     * @param value 配置文件中的值
     * @return 对应的枚举
     */
    public static LLMTypeEnum getByValue(String value) {
        for (LLMTypeEnum type : values()) {
            if (type.getValue().equalsIgnoreCase(value)) {
                return type;
            }
        }
        // 默认返回阿里云API
        return ALIYUN;
    }
}
