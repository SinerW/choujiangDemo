package com.sjzd.business;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * 业务服务启动类
 *
 * @author sjzd
 * @since 2024-06-18
 */
@SpringBootApplication(scanBasePackages = "com.sjzd")
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.sjzd.business.feign")
@MapperScan("com.sjzd.business.mapper")
public class BusinessApplication {

    public static void main(String[] args) {
        SpringApplication.run(BusinessApplication.class, args);
        System.out.println(""
                +"========================================"
                   +"数据字典组织机构服务 启动成功！"
                   +"服务端口: 8080"
                   +"文档地址: http://localhost:8080/doc.html"
                +"========================================"
                +"");
    }
}
