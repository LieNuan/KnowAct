package com.knowact.auth;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * ka-auth 服务启动类（端口 9000）。
 * scanBasePackages = "com.knowact"：扩大组件扫描范围，这样 ka-common 里的
 * UserContextFilter、GlobalExceptionHandler 等公共组件也能被扫描并注册。
 */
@SpringBootApplication(scanBasePackages = "com.knowact")
// 告诉 MyBatis 去这个包下扫描 @Mapper 接口并生成代理实现
@MapperScan("com.knowact.auth.mapper")
public class AuthApplication {
    public static void main(String[] args) {
        // 启动 Spring Boot 应用
        SpringApplication.run(AuthApplication.class, args);
    }
}
