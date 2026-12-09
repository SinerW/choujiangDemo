package com.sjzd.business.config;

import org.springframework.context.annotation.Configuration;

/**
 * Sentinel 配置
 * 规则已通过 application.yml 配置 Nacos 数据源，无需 Java 配置
 *
 * @author sjzd
 * @since 2024-06-18
 */
@Configuration
public class SentinelConfig {
    // 配置在 application.yml 中：
    // spring.cloud.sentinel.datasource.flow.nacos.*
    // 流控规则会自动从 Nacos 加载
}

