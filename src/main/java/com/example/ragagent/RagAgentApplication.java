package com.example.ragagent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * RAG Agent项目启动类
 */
@SpringBootApplication
public class RagAgentApplication {
    public static void main(String[] args) {
        SpringApplication.run(RagAgentApplication.class, args);
        System.out.println("=====================================");
        System.out.println("RAG Agent服务启动成功！");
        System.out.println("API文档地址：http://localhost:8080/api/swagger-ui/index.html");
        System.out.println("H2数据库控制台：http://localhost:8080/api/h2-console");
        System.out.println("=====================================");
    }
}