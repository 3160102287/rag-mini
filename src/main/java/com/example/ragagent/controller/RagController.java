package com.example.ragagent.controller;

import com.example.ragagent.factory.LLMFactory;
import com.example.ragagent.service.VectorService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.io.MemoryUsageSetting;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/**
 * RAG核心控制器（文档上传、智能问答、文档删除）
 */
@Slf4j
@RestController
@RequestMapping("/rag")
@RequiredArgsConstructor
@Tag(name = "RAG接口", description = "文档上传、智能问答、文档删除")
public class RagController {
    private final VectorService vectorService;
    private final LLMFactory llmFactory;

    /**
     * 上传文档并切片入库
     */
    @PostMapping("/upload")
    @Operation(summary = "文档上传", description = "支持PDF/Word(.docx)文档，自动切片并入库Milvus")
    public ResponseEntity<Map<String, Object>> uploadDoc(
            @Parameter(description = "文档文件（PDF/Word）", required = true)
            @RequestParam("file") MultipartFile file) {
        Map<String, Object> result = new HashMap<>();

        try {
            // 1. 校验文件
            if (file.isEmpty()) {
                result.put("code", 400);
                result.put("msg", "文件不能为空");
                return ResponseEntity.badRequest().body(result);
            }

            String originalFilename = file.getOriginalFilename();
            log.info("开始处理文档：{} | 大小：{}KB", originalFilename, file.getSize() / 1024);

            // 2. 生成文档MD5（唯一标识）
            String docMd5 = getFileMd5(file);

            // 3. 文档内容提取
            List<String> chunks = extractDocChunks(file, originalFilename);
            if (chunks.isEmpty()) {
                result.put("code", 400);
                result.put("msg", "文档内容提取失败");
                return ResponseEntity.badRequest().body(result);
            }

            // 4. 向量入库
            vectorService.storeChunks(chunks, docMd5);

            // 5. 返回结果
            result.put("code", 200);
            result.put("msg", "文档上传成功");
            result.put("data", Map.of(
                    "docMd5", docMd5,
                    "fileName", originalFilename,
                    "chunkCount", chunks.size()
            ));
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("文档上传失败", e);
            result.put("code", 500);
            result.put("msg", "文档上传失败：" + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(result);
        }
    }

    /**
     * 智能问答（RAG）
     */
    @PostMapping("/chat")
    @Operation(summary = "智能问答", description = "基于上传的文档进行问答，自动检索相似内容")
    public ResponseEntity<Map<String, Object>> chat(
            @Parameter(description = "用户问题", required = true)
            @RequestParam("question") String question,
            @Parameter(description = "返回相似文本数量", required = false, example = "5")
            @RequestParam(defaultValue = "5") int topK) {
        Map<String, Object> result = new HashMap<>();

        try {
            log.info("接收问答请求：{} | TopK：{}", question, topK);

            // 1. 检索相似文本
            List<String> similarChunks = vectorService.searchSimilar(question, topK);

            // 2. 构建提示词（上下文+问题）
            String prompt = buildRAGPrompt(question, similarChunks);

            // 3. 调用大模型（自动切换阿里云/Ollama）
            String answer = llmFactory.getLLMService().generateAnswer(prompt);

            // 4. 返回结果
            result.put("code", 200);
            result.put("msg", similarChunks.isEmpty() ? "未检索到相关文档，直接回答问题" : "基于文档回答问题");
            result.put("data", Map.of(
                    "question", question,
                    "answer", answer,
                    "similarChunks", similarChunks
            ));
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("问答失败", e);
            result.put("code", 500);
            result.put("msg", "问答失败：" + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(result);
        }
    }

    /**
     * 删除文档（根据MD5）
     */
    @DeleteMapping("/delete")
    @Operation(summary = "删除文档", description = "根据文档MD5删除对应的向量切片")
    public ResponseEntity<Map<String, Object>> deleteDoc(
            @Parameter(description = "文档MD5", required = true)
            @RequestParam("docMd5") String docMd5) {
        Map<String, Object> result = new HashMap<>();

        try {
            log.info("删除文档：{}", docMd5);

            // 1. 删除向量切片
            vectorService.deleteChunksByDocMd5(docMd5);

            // 2. 返回结果
            result.put("code", 200);
            result.put("msg", "文档删除成功");
            result.put("data", Map.of("docMd5", docMd5));
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            log.error("删除文档失败", e);
            result.put("code", 500);
            result.put("msg", "删除文档失败：" + e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(result);
        }
    }

    // ---------------------- 私有工具方法 ----------------------

    /**
     * 生成文件MD5（使用自定义padStart，兼容所有JDK）
     */
    private String getFileMd5(MultipartFile file) throws NoSuchAlgorithmException, IOException {
        MessageDigest md = MessageDigest.getInstance("MD5");
        md.update(file.getBytes());
        String md5 = new BigInteger(1, md.digest()).toString(16);

        // 调用自定义的padStart方法，补全32位MD5（替代原生String.padStart）
        md5 = padStart(md5, 32, '0');
        return md5;
    }

    /**
     * 手动实现padStart功能（兼容所有JDK版本）
     * @param str 原字符串
     * @param length 目标长度
     * @param padChar 补全字符
     * @return 补全后的字符串
     */
    private String padStart(String str, int length, char padChar) {
        // 若原字符串长度 >= 目标长度，直接返回
        if (str == null || str.length() >= length) {
            return str;
        }
        // 计算需要补的字符数
        int padLength = length - str.length();
        StringBuilder sb = new StringBuilder();
        // 补全字符
        for (int i = 0; i < padLength; i++) {
            sb.append(padChar);
        }
        // 拼接原字符串
        sb.append(str);
        return sb.toString();
    }

    /**
     * 提取文档切片（支持PDF/Word）
     */
    private List<String> extractDocChunks(MultipartFile file, String fileName) throws Exception {
        List<String> chunks = new ArrayList<>();
        String content = "";

        // 1. 解析PDF
        if (fileName.endsWith(".pdf")) {
            try (InputStream is = file.getInputStream(); PDDocument document = PDDocument.load(is)) {
                PDFTextStripper stripper = new PDFTextStripper();
                content = stripper.getText(document);
            }
        }
//        if (fileName.endsWith(".pdf")) {
//            try (InputStream is = file.getInputStream()) {
//                // PDFBox 3.0.2 官方推荐写法：通过 loader 构建
//                PDDocument document = PDDocument.loader()
//                        .load(is, MemoryUsageSetting.setupMainMemoryOnly());
//                PDFTextStripper stripper = new PDFTextStripper();
//                content = stripper.getText(document);
//                document.close();
//            }
//        }
        // 2. 解析Word(.docx)
        else if (fileName.endsWith(".docx")) {
            try (InputStream is = file.getInputStream(); XWPFDocument document = new XWPFDocument(is)) {
                StringBuilder sb = new StringBuilder();
                for (XWPFParagraph paragraph : document.getParagraphs()) {
                    sb.append(paragraph.getText()).append("\n");
                }
                content = sb.toString();
            }
        }
        // 3. 不支持的格式
        else {
            throw new RuntimeException("仅支持PDF和Word(.docx)格式");
        }

        // 4. 文本切片（每个切片500字）
        String[] lines = content.split("\\n");
        StringBuilder chunk = new StringBuilder();
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            if (chunk.length() + line.length() > 500) {
                chunks.add(chunk.toString().trim());
                chunk = new StringBuilder();
            }
            chunk.append(line).append(" ");
        }
        if (chunk.length() > 0) {
            chunks.add(chunk.toString().trim());
        }

        return chunks;
    }

    /**
     * 构建RAG提示词
     */
    private String buildRAGPrompt(String question, List<String> similarChunks) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("请基于以下参考文档回答问题，仅使用文档中的信息，不要编造内容：\n");
        prompt.append("参考文档：\n");
        for (int i = 0; i < similarChunks.size(); i++) {
            prompt.append(i + 1).append(". ").append(similarChunks.get(i)).append("\n");
        }
        prompt.append("\n用户问题：").append(question).append("\n");
        prompt.append("\n回答要求：清晰、简洁、准确，仅基于参考文档回答。");
        return prompt.toString();
    }
}
