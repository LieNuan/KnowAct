package com.knowact.knowledge.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 异步线程池配置：文档入库（解析、切片、向量化）比较耗时，
 * 上传接口先返回 PENDING，再由这个线程池在后台慢慢处理。
 */
@Configuration
public class AsyncConfig {

    /**
     * 文档入库专用线程池，Bean 名称为 ingestExecutor，
     * 对应 IngestService 上的 @Async("ingestExecutor")。
     */
    @Bean("ingestExecutor")
    public ThreadPoolTaskExecutor ingestExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        // 核心线程数 2：平时常驻 2 个线程
        executor.setCorePoolSize(2);
        // 最大线程数 4：任务多时最多扩到 4 个线程
        executor.setMaxPoolSize(4);
        // 队列容量 100：线程都在忙时，最多排队 100 个入库任务
        executor.setQueueCapacity(100);
        // 线程名前缀，方便在日志里认出是入库线程，如 kb-ingest-1
        executor.setThreadNamePrefix("kb-ingest-");
        // 初始化线程池
        executor.initialize();
        return executor;
    }
}
