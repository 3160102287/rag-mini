package com.example.ragagent.service;

import com.example.ragagent.config.MilvusConfig;
import io.milvus.client.MilvusServiceClient;
import io.milvus.grpc.DataType;
//import io.milvus.grpc.ScoreResult;
import io.milvus.grpc.SearchResultData;
import io.milvus.grpc.SearchResults;
import io.milvus.param.*;
import io.milvus.param.collection.CreateCollectionParam;
import io.milvus.param.collection.FieldType;
import io.milvus.param.collection.HasCollectionParam;
import io.milvus.param.collection.LoadCollectionParam;
import io.milvus.param.collection.FlushParam; // ✅ 最终正确路径
import io.milvus.param.dml.DeleteParam;
import io.milvus.param.dml.InsertParam;
import io.milvus.param.dml.SearchParam;
import io.milvus.param.index.CreateIndexParam;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Milvus向量库服务（适配 2.4.4 最终版，解决所有包路径/方法名问题）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class VectorService {
    private final MilvusConfig milvusConfig;
    private final MilvusServiceClient milvusClient;

    /**
     * 初始化向量库集合
     */
    public void initCollection() {
        String collectionName = milvusConfig.getCollectionName();

        // 检查集合是否存在
        R<Boolean> existsResponse = milvusClient.hasCollection(
                HasCollectionParam.newBuilder().withCollectionName(collectionName).build()
        );
        if (existsResponse.getData()) {
            log.info("Milvus集合已存在：{}", collectionName);
            return;
        }

        // 定义集合字段
        List<FieldType> fields = new ArrayList<>();
        fields.add(FieldType.newBuilder()
                .withName("id")
                .withDataType(DataType.Int64)
                .withPrimaryKey(true)
                .withAutoID(true)
                .build());
        fields.add(FieldType.newBuilder()
                .withName("content")
                .withDataType(DataType.VarChar)
                .withMaxLength(1000)
                .build());
        fields.add(FieldType.newBuilder()
                .withName("vector")
                .withDataType(DataType.FloatVector)
                .withDimension(milvusConfig.getVectorDimension())
                .build());
        fields.add(FieldType.newBuilder()
                .withName("doc_md5")
                .withDataType(DataType.VarChar)
                .withMaxLength(32)
                .build());

        // 创建集合
        R<RpcStatus> createResponse = milvusClient.createCollection(
                CreateCollectionParam.newBuilder()
                        .withCollectionName(collectionName)
                        .withFieldTypes(fields)
                        .withShardsNum(1)
                        .build()
        );
        if (createResponse.getStatus() != R.Status.Success.getCode()) {
            throw new RuntimeException("创建Milvus集合失败：" + createResponse.getMessage());
        }

        // 创建索引
        R<RpcStatus> indexResponse = milvusClient.createIndex(
                CreateIndexParam.newBuilder()
                        .withCollectionName(collectionName)
                        .withFieldName("vector")
                        .withIndexType(IndexType.IVF_FLAT)
                        .withMetricType(MetricType.COSINE)
                        .withExtraParam("{\"nlist\":1024}")
                        .build()
        );
        if (indexResponse.getStatus() != R.Status.Success.getCode()) {
            throw new RuntimeException("创建向量索引失败：" + indexResponse.getMessage());
        }

        // 加载集合
        R<RpcStatus> loadResponse = milvusClient.loadCollection(
                LoadCollectionParam.newBuilder().withCollectionName(collectionName).build()
        );
        if (loadResponse.getStatus() != R.Status.Success.getCode()) {
            throw new RuntimeException("加载集合失败：" + loadResponse.getMessage());
        }

        log.info("Milvus集合初始化成功：{}", collectionName);
    }

    /**
     * 存储文本切片到向量库
     */
    public void storeChunks(List<String> chunks, String docMd5) {
        if (chunks == null || chunks.isEmpty()) {
            log.warn("切片列表为空，无需入库");
            return;
        }

        initCollection();
        String collectionName = milvusConfig.getCollectionName();

        // 准备插入数据
        List<InsertParam.Field> insertFields = new ArrayList<>();
        List<String> contentList = new ArrayList<>();
        List<List<Float>> vectorList = new ArrayList<>();
        List<String> md5List = new ArrayList<>();

        for (String chunk : chunks) {
            contentList.add(chunk);
            vectorList.add(generateMockVector());
            md5List.add(docMd5);
        }

        // 构建插入字段
        insertFields.add(new InsertParam.Field("content", contentList));
        insertFields.add(new InsertParam.Field("vector", vectorList));
        insertFields.add(new InsertParam.Field("doc_md5", md5List));

        // 执行插入
        R<?> insertResponse = milvusClient.insert(
                InsertParam.newBuilder()
                        .withCollectionName(collectionName)
                        .withFields(insertFields)
                        .build()
        );
        if (insertResponse.getStatus() != R.Status.Success.getCode()) {
            throw new RuntimeException("向量入库失败：" + insertResponse.getMessage());
        }

        // 刷新集合（collection 包下的 FlushParam）
        milvusClient.flush(FlushParam.newBuilder()
                .withCollectionNames(Collections.singletonList(collectionName))
                .build());

        log.info("向量入库成功：{} | MD5：{} | 数量：{}", collectionName, docMd5, chunks.size());
    }

    /**
     * 相似向量检索（修复 getResultsList() 问题）
     */
    public List<String> searchSimilar(String question, int topK) {
        initCollection();
        String collectionName = milvusConfig.getCollectionName();
        List<Float> questionVector = generateMockVector();

        // 构建检索参数
        SearchParam searchParam = SearchParam.newBuilder()
                .withCollectionName(collectionName)
                .withMetricType(MetricType.COSINE)
                .withTopK(topK)
                .withVectors(List.of(questionVector))
                .withVectorFieldName("vector")
                .withOutFields(List.of("content"))
                .withParams("{\"nprobe\":10}")
                .build();

        // 执行检索
        R<?> searchResponse = milvusClient.search(searchParam);
        if (searchResponse.getStatus() != R.Status.Success.getCode()) {
            throw new RuntimeException("Milvus 检索失败: " + searchResponse.getMessage());
        }

        // 解析结果
        List<String> similarChunks = new ArrayList<>();
        try {
            // 修复后的反射解析代码
            Object grpcResultsObj = searchResponse.getData();
            if (grpcResultsObj == null) {
                log.warn("检索结果为空");
                return similarChunks;
            }

            java.lang.reflect.Method getResultsMethod = grpcResultsObj.getClass().getMethod("getResults");
            Object resultDataObj = getResultsMethod.invoke(grpcResultsObj);
            if (resultDataObj == null) {
                log.warn("检索结果数据为空");
                return similarChunks;
            }

            List<Object> scoreResultList = new ArrayList<>();
            try {
                java.lang.reflect.Method getResultsListMethod = resultDataObj.getClass().getMethod("getResultsList");
                List<?> tempList = (List<?>) getResultsListMethod.invoke(resultDataObj);
                if (tempList != null) {
                    for (Object obj : tempList) {
                        scoreResultList.add(obj);
                    }
                }
            } catch (NoSuchMethodException e) {
                java.lang.reflect.Method getResultsCountMethod = resultDataObj.getClass().getMethod("getResultsCount");
                int count = (Integer) getResultsCountMethod.invoke(resultDataObj);
//                java.lang.reflect.Method getResultsMethod = resultDataObj.getClass().getMethod("getResults", int.class);
                for (int i = 0; i < count; i++) {
                    scoreResultList.add(getResultsMethod.invoke(resultDataObj, i));
                }
            }

            if (scoreResultList.isEmpty()) {
                log.warn("无检索结果");
                return similarChunks;
            }

            for (Object scoreResultObj : scoreResultList) {
                if (scoreResultObj == null) continue;

                java.lang.reflect.Method getFieldsDataMethod = scoreResultObj.getClass().getMethod("getFieldsDataList");
                List<?> fieldDataList = (List<?>) getFieldsDataMethod.invoke(scoreResultObj);
                if (fieldDataList == null || fieldDataList.isEmpty()) {
                    continue;
                }

                String content = null;
                float score = 0.0f;
                for (Object fieldDataObj : fieldDataList) {
                    if (fieldDataObj == null) {
                        continue;
                    }

                    java.lang.reflect.Method getFieldNameMethod = fieldDataObj.getClass().getMethod("getFieldName");
                    String fieldName = (String) getFieldNameMethod.invoke(fieldDataObj);

                    if ("content".equals(fieldName)) {
                        try {
                            java.lang.reflect.Method getVarcharDataMethod = fieldDataObj.getClass().getMethod("getVarcharData");
                            Object varcharDataObj = getVarcharDataMethod.invoke(fieldDataObj);
                            java.lang.reflect.Method getDataMethod = varcharDataObj.getClass().getMethod("getData", int.class);
                            content = (String) getDataMethod.invoke(varcharDataObj, 0);
                        } catch (Exception e) {
                            try {
                                java.lang.reflect.Field dataField = fieldDataObj.getClass().getDeclaredField("data");
                                dataField.setAccessible(true);
                                Object dataObj = dataField.get(fieldDataObj);
                                if (dataObj instanceof List<?>) {
                                    List<?> dataList = (List<?>) dataObj;
                                    if (!dataList.isEmpty() && dataList.get(0) instanceof String) {
                                        content = (String) dataList.get(0);
                                    }
                                }
                            } catch (Exception ex) {
                                log.warn("提取content字段失败", ex);
                            }
                        }
                    }

                    if (score == 0.0f) {
                        try {
                            java.lang.reflect.Method getScoreMethod = scoreResultObj.getClass().getMethod("getScore");
                            score = (Float) getScoreMethod.invoke(scoreResultObj);
                        } catch (Exception e) {
                            score = 0.0f;
                        }
                    }
                }

                if (content != null && !content.isBlank()) {
                    similarChunks.add(content);
                    int subLength = Math.min(50, content.length());
                    log.debug("检索结果 | 相似度: {} | 内容前{}: {}", score, subLength, content.substring(0, subLength));
                }
            }
        } catch (Exception e) {
            log.error("解析检索结果失败", e);
            throw new RuntimeException("解析检索结果失败：" + e.getMessage());
        }

        log.info("检索完成 | 集合: {} | TopK: {} | 有效结果: {}", collectionName, topK, similarChunks.size());
        return similarChunks;
    }

    /**
     * 根据MD5删除向量切片
     */
    public void deleteChunksByDocMd5(String docMd5) {
        if (docMd5 == null || docMd5.isEmpty()) {
            throw new RuntimeException("文档MD5不能为空");
        }

        String collectionName = milvusConfig.getCollectionName();
        String deleteExpr = String.format("doc_md5 == '%s'", docMd5);

        // 执行删除
        R<?> deleteResponse = milvusClient.delete(
                DeleteParam.newBuilder()
                        .withCollectionName(collectionName)
                        .withExpr(deleteExpr)
                        .build()
        );
        if (deleteResponse.getStatus() != R.Status.Success.getCode()) {
            throw new RuntimeException("向量切片删除失败：" + deleteResponse.getMessage());
        }

        // 刷新集合
        milvusClient.flush(FlushParam.newBuilder()
                .withCollectionNames(Collections.singletonList(collectionName))
                .build());

        log.info("向量切片删除成功：{} | MD5：{}", collectionName, docMd5);
    }

    /**
     * 生成模拟向量
     */
    private List<Float> generateMockVector() {
        List<Float> vector = new ArrayList<>();
        int dimension = milvusConfig.getVectorDimension();
        Random random = new Random();

        for (int i = 0; i < dimension; i++) {
            vector.add(random.nextFloat());
        }
        return vector;
    }
}