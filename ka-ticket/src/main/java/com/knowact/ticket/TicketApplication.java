package com.knowact.ticket;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * ka-ticket 服务启动类（端口 9003）。
 * scanBasePackages = "com.knowact"：同时扫描 ka-common 里的公共组件（如 UserContextFilter）。
 */
@SpringBootApplication(scanBasePackages = "com.knowact")
// 告诉 MyBatis 扫描这个包下的 @Mapper 接口并生成代理实现
@MapperScan("com.knowact.ticket.mapper")
public class TicketApplication {
    public static void main(String[] args) {
        // 启动 Spring Boot 应用
        SpringApplication.run(TicketApplication.class, args);
    }
}
