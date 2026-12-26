package com.knowact.eval;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication(scanBasePackages = "com.knowact")
@MapperScan("com.knowact.eval.mapper")
@EnableFeignClients(basePackages = "com.knowact.eval.feign")
public class EvalApplication {
    public static void main(String[] args) {
        SpringApplication.run(EvalApplication.class, args);
    }
}
