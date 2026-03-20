package com.example.ragagent.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 文档元信息实体类
 * 对应数据库表：document_meta
 * 存储上传文档的核心信息，用于去重和管理
 */
@Data
@Entity
@Table(name = "document_meta")
public class DocumentEntity {
    /**
     * 主键ID（自增）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 文档本地路径
     * 唯一约束，防止同一路径重复上传
     */
    @Column(nullable = false, unique = true)
    private String filePath;

    /**
     * 文档MD5值
     * 唯一约束，用于内容去重（不同路径相同内容也会被识别）
     */
    @Column(nullable = false, unique = true)
    private String md5;

    /**
     * 文档名称（如：test.pdf）
     */
    @Column(nullable = false)
    private String fileName;

    /**
     * 文档类型（如：pdf、docx）
     */
    @Column(nullable = false)
    private String fileType;

    /**
     * 文档大小（字节）
     */
    private Long fileSize;

    /**
     * 切片数量
     * 记录该文档被切分成多少个向量片段
     */
    private Integer chunkCount;

    /**
     * 上传时间
     */
    @Column(nullable = false)
    private LocalDateTime uploadTime;

    /**
     * 预持久化方法
     * 在保存到数据库前自动设置上传时间
     */
    @PrePersist
    public void prePersist() {
        this.uploadTime = LocalDateTime.now();
    }
}
