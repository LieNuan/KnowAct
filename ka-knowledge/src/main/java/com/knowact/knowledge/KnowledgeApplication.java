package com.knowact.knowledge;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * ka-knowledge 服务启动类（端口 9001）：知识库、文档解析切片向量化、混合检索、评测索引。
 * scanBasePackages = "com.knowact"：同时扫描 ka-common 里的公共组件（如 UserContextFilter）。
 */
@SpringBootApplication(scanBasePackages = "com.knowact")
// 告诉 MyBatis 扫描这个包下的 @Mapper 接口并生成代理实现
@MapperScan("com.knowact.knowledge.mapper")
// 开启 @Async 支持：IngestService.ingestAsync() 会在 ingestExecutor 线程池里异步执行文档入库
@EnableAsync
public class KnowledgeApplication {
    public static void main(String[] args) {
        // 启动 Spring Boot 应用
        SpringApplication.run(KnowledgeApplication.class, args);
    }
}
