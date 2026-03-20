package com.example.ragagent.service;

import com.example.ragagent.entity.DocumentEntity;
import com.example.ragagent.repository.DocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * 文档元信息管理服务
 * 核心功能：
 * 1. 文档上传去重判断（MD5）
 * 2. 文档元信息CRUD
 * 3. 文档删除（原子操作：删除元信息 + 删除向量切片）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentMetaService {
    /**
     * 文档元信息DAO（自动注入）
     */
    private final DocumentRepository documentRepository;

    /**
     * 文档处理服务（自动注入）
     */
    private final DocumentProcessor documentProcessor;

    /**
     * 向量库服务（自动注入）
     */
    private final VectorService vectorService;

    /**
     * 判断文档是否已上传（基于MD5去重）
     * @param filePath 文档路径
     * @return true-已上传，false-未上传
     */
    public boolean isDocumentExists(String filePath) {
        // 提取文档元信息（含MD5）
        DocumentEntity meta = documentProcessor.extractDocumentMeta(filePath);

        // 根据MD5查询数据库
        Optional<DocumentEntity> existsDoc = documentRepository.findByMd5(meta.getMd5());

        boolean exists = existsDoc.isPresent();
        if (exists) {
            log.info("文档已存在（MD5去重）：{} | MD5：{}", filePath, meta.getMd5());
        }

        return exists;
    }

    /**
     * 保存文档元信息到数据库
     * @param filePath 文档路径
     * @param chunks 文本切片列表（用于记录切片数量）
     * @return 保存后的文档元信息
     */
    public DocumentEntity saveDocumentMeta(String filePath, List<String> chunks) {
        // 提取文档元信息
        DocumentEntity meta = documentProcessor.extractDocumentMeta(filePath);

        // 设置切片数量
        meta.setChunkCount(chunks.size());

        // 保存到数据库
        DocumentEntity savedMeta = documentRepository.save(meta);

        log.info("文档元信息保存成功：{} | ID：{} | 切片数：{}",
                meta.getFileName(), savedMeta.getId(), chunks.size());

        return savedMeta;
    }

    /**
     * 查询所有已上传的文档列表
     * @return 文档元信息列表
     */
    public List<DocumentEntity> listAllDocuments() {
        List<DocumentEntity> documents = documentRepository.findAll();
        log.info("查询文档列表完成，总数：{}", documents.size());
        return documents;
    }

    /**
     * 根据ID查询单个文档
     * @param id 文档ID
     * @return 文档元信息（Optional包装）
     */
    public Optional<DocumentEntity> getDocumentById(Long id) {
        return documentRepository.findById(id);
    }

    /**
     * 删除文档（原子操作）
     * 事务注解保证：要么元信息和向量切片都删除，要么都不删除
     * @param id 文档ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteDocument(Long id) {
        // 1. 查询文档元信息（不存在则抛异常）
        DocumentEntity document = documentRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("文档不存在，ID：" + id));

        String docMd5 = document.getMd5();
        String fileName = document.getFileName();

        log.info("开始删除文档：{} | ID：{} | MD5：{}", fileName, id, docMd5);

        // 2. 删除向量库中的所有切片
        vectorService.deleteChunksByDocMd5(docMd5);

        // 3. 删除数据库中的元信息
        documentRepository.deleteById(id);

        log.info("文档删除成功：{} | ID：{}", fileName, id);
    }
}
