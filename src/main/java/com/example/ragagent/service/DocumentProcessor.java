package com.example.ragagent.service;

import com.example.ragagent.config.DocumentConfig;
import com.example.ragagent.entity.DocumentEntity;
import com.example.ragagent.util.MD5Util;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 文档处理服务
 * 核心功能：
 * 1. 解析PDF/Word文档，提取文本内容
 * 2. 文本清洗和标准化
 * 3. 文本切片（按固定长度切分，保留重叠）
 * 4. 提取文档元信息（MD5、大小、类型等）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentProcessor {
    /**
     * 文档处理配置（自动注入）
     */
    private final DocumentConfig documentConfig;

    /**
     * 解析本地文档，提取文本内容
     * 支持PDF（.pdf）和Word（.docx）格式
     * @param filePath 文档本地路径
     * @return 清洗后的文本内容
     * @throws Exception 解析异常
     */
    public String parseDocument(String filePath) throws Exception {
        // 创建文件对象
        File file = new File(filePath);

        // 校验文件是否存在
        if (!file.exists()) {
            throw new RuntimeException("文件不存在：" + filePath);
        }

        // 提取文件后缀（小写）
        String fileName = file.getName();
        String fileType = fileName.substring(fileName.lastIndexOf(".") + 1).toLowerCase();

        // 校验文件类型是否支持
        if (!documentConfig.isSupportType(fileType)) {
            throw new RuntimeException("不支持的文件类型：" + fileType +
                    "，支持的类型：" + documentConfig.getSupportTypes());
        }

        // 文本内容构建器
        StringBuilder content = new StringBuilder();

        // 解析PDF文档
        if ("pdf".equals(fileType)) {
            try (PDDocument document = PDDocument.load(file)) {
                // PDF文本提取器
                PDFTextStripper stripper = new PDFTextStripper();
                // 提取全部文本
                content.append(stripper.getText(document));
                log.info("PDF文档解析完成：{}，页数：{}", fileName, document.getNumberOfPages());
            }
        }
        // 解析Word文档（.docx）
        else if ("docx".equals(fileType)) {
            try (XWPFDocument document = new XWPFDocument(new FileInputStream(file))) {
                // 遍历所有段落
                for (XWPFParagraph paragraph : document.getParagraphs()) {
                    String paraText = paragraph.getText().trim();
                    if (!paraText.isEmpty()) {
                        content.append(paraText).append("\n");
                    }
                }
                log.info("Word文档解析完成：{}，段落数：{}", fileName, document.getParagraphs().size());
            }
        }

        // 文本清洗：去除多余空格、换行、制表符
        String cleanContent = content.toString()
                .replaceAll("\\s+", " ")        // 多个空格替换为单个
                .replaceAll("\\n+", "\n")        // 多个换行替换为单个
                .replaceAll("\\t+", "")          // 去除制表符
                .trim();                         // 去除首尾空格

        log.info("文档文本清洗完成：{}，原始长度：{}，清洗后长度：{}",
                fileName, content.length(), cleanContent.length());

        return cleanContent;
    }

    /**
     * 文本切片（分块）
     * 将长文本切分为固定长度的小片段，保留重叠部分保证上下文连续
     * @param text 待切片的文本
     * @return 切片后的文本列表
     */
    public List<String> splitText(String text) {
        // 空文本直接返回空列表
        if (text == null || text.isEmpty()) {
            log.warn("待切片文本为空，返回空列表");
            return new ArrayList<>();
        }

        // 获取配置的切片大小和重叠长度
        int chunkSize = documentConfig.getChunkSize();
        int chunkOverlap = documentConfig.getChunkOverlap();

        // 切片结果列表
        List<String> chunks = new ArrayList<>();

        // 起始位置
        int start = 0;
        int textLength = text.length();

        // 循环切片
        while (start < textLength) {
            // 计算结束位置（不超过文本长度）
            int end = Math.min(start + chunkSize, textLength);
            // 截取切片
            String chunk = text.substring(start, end);
            // 添加到结果列表
            chunks.add(chunk);

            // 计算下一个起始位置（保留重叠）
            start += chunkSize - chunkOverlap;

            // 防止死循环（最后一个切片可能不足重叠长度）
            if (start >= textLength) {
                break;
            }
        }

        log.info("文本切片完成，总长度：{}，切片大小：{}，重叠长度：{}，切片数量：{}",
                textLength, chunkSize, chunkOverlap, chunks.size());

        return chunks;
    }

    /**
     * 提取文档元信息
     * 包括：路径、MD5、名称、类型、大小等
     * @param filePath 文档路径
     * @return 文档元信息实体
     */
    public DocumentEntity extractDocumentMeta(String filePath) {
        File file = new File(filePath);
        if (!file.exists()) {
            throw new RuntimeException("文件不存在：" + filePath);
        }

        // 计算文件MD5
        String md5 = MD5Util.calculateFileMD5(file);

        // 提取文件基本信息
        String fileName = file.getName();
        String fileType = fileName.substring(fileName.lastIndexOf(".") + 1).toLowerCase();
        long fileSize = file.length();

        // 构建文档元信息实体
        DocumentEntity meta = new DocumentEntity();
        meta.setFilePath(filePath);
        meta.setMd5(md5);
        meta.setFileName(fileName);
        meta.setFileType(fileType);
        meta.setFileSize(fileSize);

        log.info("文档元信息提取完成：{} | MD5：{} | 大小：{}KB | 类型：{}",
                fileName, md5, fileSize / 1024, fileType);

        return meta;
    }
}