package com.demo.provider;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 单独启动 provider 进程，模拟真实 Dubbo 被调方。
 */
@SpringBootApplication
@EnableDubbo(scanBasePackages = "com.demo.provider")
public class ProviderApplication {

    public static void main(String[] args) {
        SpringApplication.run(ProviderApplication.class, args);
    }
}
