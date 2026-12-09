package com.sjzd.gateway.filter;

import cn.hutool.jwt.JWT;
import cn.hutool.jwt.JWTUtil;
import com.alibaba.fastjson2.JSON;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 全局鉴权过滤器
 *
 * @author sjzd
 * @since 2024-06-18
 */
@Slf4j
@Component
public class AuthGlobalFilter implements GlobalFilter, Ordered {

    /**
     * JWT 密钥
     */
    @Value("${jwt.secret}")
    private String jwtSecret;

    /**
     * 白名单路径（免鉴权）
     * 注意：这里应该使用网关接收的实际路径，而不是转发后的服务路径
     */
    private static final List<String> WHITE_LIST = Arrays.asList(
            "/api-business/user/login",     // 网关接收的实际路径
            "/api-business/user/login-json", // JSON格式登录
            "/api-business/user/register",
            "/doc.html",
            "/swagger-resources",
            "/v3/api-docs",
            "/health"                                // 健康检查
    );

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        log.info("请求路径: {}", path);

        // OPTIONS 请求直接放行
        if ("OPTIONS".equals(request.getMethod().name())) {
            return chain.filter(exchange);
        }

        // 白名单检查
        if (isWhiteList(path)) {
            return chain.filter(exchange);
        }

        // 获取 token
        String token = request.getHeaders().getFirst("Authorization");
        if (token == null || token.isEmpty()) {
            return unauthorized(exchange.getResponse(), "未携带 Token");
        }

        // 去掉 Bearer 前缀
        if (token.startsWith("Bearer ")) {
            token = token.substring(7);
        }

        // 验证 JWT（示例，实际应根据业务调整）
        try {
            // 验证 JWT 签名和有效期
            if (!JWTUtil.verify(token, jwtSecret.getBytes())) {
                return unauthorized(exchange.getResponse(), "Token 验证失败");
            }

            // 解析 JWT，将用户信息放入 header 传递给下游
            JWT jwt = JWTUtil.parseToken(token);
            String userCode = jwt.getPayload().getClaim("userCode").toString();
            String userName = jwt.getPayload().getClaim("userName").toString();

            // 构建新的请求，添加用户信息到 header
            ServerHttpRequest newRequest = request.mutate()
                    .header("X-User-Code", userCode)
                    .header("X-User-Name", userName)
                    .build();

            return chain.filter(exchange.mutate().request(newRequest).build());

        } catch (Exception e) {
            log.error("Token 解析失败: {}", e.getMessage());
            return unauthorized(exchange.getResponse(), "Token 解析失败");
        }
    }

    /**
     * 判断是否在白名单中
     */
    private boolean isWhiteList(String path) {
        return WHITE_LIST.stream().anyMatch(path::startsWith);
    }

    /**
     * 返回未授权响应
     */
    private Mono<Void> unauthorized(ServerHttpResponse response, String message) {
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        Map<String, Object> result = new HashMap<>();
        result.put("code", 401);
        result.put("message", message);
        result.put("data", null);

        DataBuffer buffer = response.bufferFactory()
                .wrap(JSON.toJSONString(result).getBytes(StandardCharsets.UTF_8));

        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        // 过滤器执行顺序，数字越小优先级越高
        return -100;
    }
}
