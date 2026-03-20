package com.example.ragagent.util;

import lombok.extern.slf4j.Slf4j;
import java.io.File;
import java.io.FileInputStream;
import java.security.MessageDigest;

/**
 * MD5工具类
 * 核心功能：计算文件的MD5值，用于文档上传去重
 */
@Slf4j
public class MD5Util {
    /**
     * 计算文件的MD5值
     * 原理：读取文件字节流，通过MessageDigest计算MD5摘要
     * @param file 待计算的文件
     * @return 文件的MD5值（32位16进制字符串）
     */
    public static String calculateFileMD5(File file) {
        // 校验文件是否存在
        if (!file.exists()) {
            log.error("文件不存在，无法计算MD5：{}", file.getAbsolutePath());
            throw new RuntimeException("文件不存在：" + file.getAbsolutePath());
        }

        try (FileInputStream fis = new FileInputStream(file)) {
            // 初始化MD5摘要算法
            MessageDigest md = MessageDigest.getInstance("MD5");

            // 缓冲区（8KB），减少IO次数
            byte[] buffer = new byte[8192];
            int length;

            // 逐块读取文件并更新摘要
            while ((length = fis.read(buffer)) != -1) {
                md.update(buffer, 0, length);
            }

            // 获取MD5摘要字节数组
            byte[] md5Bytes = md.digest();

            // 转换为32位16进制字符串
            StringBuilder sb = new StringBuilder();
            for (byte b : md5Bytes) {
                sb.append(String.format("%02x", b));
            }

            String md5 = sb.toString();
            log.info("文件MD5计算完成：{} -> {}", file.getName(), md5);
            return md5;
        } catch (Exception e) {
            log.error("计算文件MD5失败：{}", file.getAbsolutePath(), e);
            throw new RuntimeException("计算文件MD5失败", e);
        }
    }
}
