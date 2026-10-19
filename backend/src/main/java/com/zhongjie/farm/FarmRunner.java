package com.zhongjie.farm;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 应用启动初始化类
 *
 * @author 茫茫然
 * @date 2026-08-29
 */
@SpringBootApplication
@EnableScheduling
public class FarmRunner {
    /**
     * 应用启动入口
     *
     * @param args 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(FarmRunner.class, args);
    }
}
