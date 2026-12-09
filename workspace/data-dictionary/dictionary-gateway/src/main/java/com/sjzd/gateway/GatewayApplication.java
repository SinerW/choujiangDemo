package com.sjzd.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 网关启动类
 *
 * @author sjzd
 * @since 2024-06-18
 */
@SpringBootApplication
@EnableDiscoveryClient
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
        System.out.println(""

                +"========================================"
                 +  "Spring Cloud Gateway 启动成功！"
                +   "访问地址: http://localhost:9090"
                   +"文档地址: http://localhost:9090/doc.html"
                +"========================================"
                +"");
    }
}
