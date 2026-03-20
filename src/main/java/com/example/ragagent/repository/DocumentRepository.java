package com.example.ragagent.repository;

import com.example.ragagent.entity.DocumentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 文档元信息数据访问层（DAO）
 * 继承JpaRepository，提供基础CRUD操作
 * 无需手动实现，Spring Data JPA自动生成代理类
 */
@Repository
public interface DocumentRepository extends JpaRepository<DocumentEntity, Long> {
    /**
     * 根据MD5查询文档
     * 用于上传时的去重判断
     * @param md5 文档MD5值
     * @return 文档元信息（Optional包装，避免空指针）
     */
    Optional<DocumentEntity> findByMd5(String md5);

    /**
     * 根据文件路径查询文档
     * @param filePath 文档本地路径
     * @return 文档元信息
     */
    Optional<DocumentEntity> findByFilePath(String filePath);

    /**
     * 根据MD5删除文档
     * @param md5 文档MD5值
     */
    void deleteByMd5(String md5);
}
