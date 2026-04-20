package com.demo.consumer;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 单独启动 consumer 进程，模拟真实 Dubbo 调用方。
 */
@SpringBootApplication
@EnableDubbo(scanBasePackages = "com.demo.consumer")
public class ConsumerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConsumerApplication.class, args);
    }
}
