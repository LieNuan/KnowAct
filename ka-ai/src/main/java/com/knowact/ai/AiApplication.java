package com.knowact.ai;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * ka-ai 服务启动类（端口 9002）
 * scanBasePackages = "com.knowact"：同时扫描 ka-common 里的全局异常处理、UserContextFilter 等公共组件
 * @EnableFeignClients：启用 OpenFeign，调用 ka-biz / ka-ticket / ka-knowledge 的内部接口
 */
@SpringBootApplication(scanBasePackages = "com.knowact")
@MapperScan("com.knowact.ai.mapper")
@EnableFeignClients(basePackages = "com.knowact.ai.feign")
public class AiApplication {
    public static void main(String[] args) {
        SpringApplication.run(AiApplication.class, args);
    }
}
