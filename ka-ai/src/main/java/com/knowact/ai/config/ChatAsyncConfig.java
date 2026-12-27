package com.knowact.ai.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 问答异步线程池配置：SSE 接口先立刻返回 emitter，真正的检索+大模型调用放到 chatExecutor 线程里执行
 */
@Configuration
public class ChatAsyncConfig {

    /** SSE 流式问答工作线程池：每个会话请求占用一个线程直到流结束 */
    @Bean("chatExecutor")
    public ThreadPoolTaskExecutor chatExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(16);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("ai-chat-");
        executor.initialize();
        return executor;
    }
}
