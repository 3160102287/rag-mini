package com.example.ragagent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

/**
 * 文档处理配置类
 * 绑定配置文件中以"document."为前缀的配置项
 */
@Data
@Component
@ConfigurationProperties(prefix = "document")
public class DocumentConfig {
    /**
     * 文本切片大小（字符数）
     * 默认：500
     */
    private Integer chunkSize = 500;

    /**
     * 切片重叠长度（保证上下文连续性）
     * 默认：50
     */
    private Integer chunkOverlap = 50;

    /**
     * 支持的文档类型（逗号分隔）
     * 默认：pdf,docx
     */
    private String supportTypes = "pdf,docx";

    /**
     * 获取支持的文档类型列表
     * @return 文档类型列表
     */
    public List<String> getSupportTypeList() {
        return Arrays.asList(supportTypes.split(","));
    }

    /**
     * 检查文件类型是否支持
     * @param fileType 文件类型（如pdf、docx）
     * @return 是否支持
     */
    public boolean isSupportType(String fileType) {
        return getSupportTypeList().contains(fileType.toLowerCase());
    }
}
