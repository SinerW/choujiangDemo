package com.example.lottery;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 实时抽奖系统启动类。
 * 骨架范围：小程序登录(模拟) -> WebSocket 长连接 -> 奖项管理 -> 号码分配 -> 随机抽奖广播。
 */
@SpringBootApplication
@EnableScheduling
@MapperScan("com.example.lottery.mapper")
public class LotteryApplication {

    public static void main(String[] args) {
        SpringApplication.run(LotteryApplication.class, args);
    }
}
