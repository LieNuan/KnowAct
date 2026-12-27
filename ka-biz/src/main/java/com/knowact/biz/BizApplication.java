package com.knowact.biz;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * ka-biz 服务启动类（端口 9005）。
 * scanBasePackages = "com.knowact"：同时扫描 ka-common 里的公共组件（如 UserContextFilter）。
 */
@SpringBootApplication(scanBasePackages = "com.knowact")
// 告诉 MyBatis 扫描这个包下的 @Mapper 接口并生成代理实现
@MapperScan("com.knowact.biz.mapper")
public class BizApplication {
    public static void main(String[] args) {
        // 启动 Spring Boot 应用
        SpringApplication.run(BizApplication.class, args);
    }
}
