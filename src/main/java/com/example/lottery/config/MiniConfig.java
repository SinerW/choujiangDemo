package com.example.lottery.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 微信小程序配置（与公司项目 wendang-mini 保持一致），读取 application.yaml 的 mini.* 。
 */
@Data
@Component
@ConfigurationProperties(prefix = "mini")
public class MiniConfig {
    private String appid;
    private String appSecret;
}
