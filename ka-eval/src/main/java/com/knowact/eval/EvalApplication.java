package com.knowact.eval;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * ka-eval 服务启动类：评测与反馈闭环服务（端口 9004）。
 * scanBasePackages 扩大为 com.knowact，是为了扫描到公共模块 ka-common 里的组件；
 * @MapperScan 指定本服务的 Mapper 接口包；@EnableFeignClients 开启 Feign，用于调用 ka-knowledge / ka-ai。
 */
@SpringBootApplication(scanBasePackages = "com.knowact")
@MapperScan("com.knowact.eval.mapper")
@EnableFeignClients(basePackages = "com.knowact.eval.feign")
public class EvalApplication {
    public static void main(String[] args) {
        SpringApplication.run(EvalApplication.class, args);
    }
}
