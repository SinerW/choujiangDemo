package com.example.lottery.config;

import com.example.lottery.websocket.LotteryWebSocketHandler;
import com.example.lottery.websocket.WsAuthInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * WebSocket 配置：原生 WebSocket（非 STOMP），端点 /ws/lottery。
 * 小程序连接示例：wx.connectSocket({ url: 'ws://host:8080/ws/lottery?token=' + token })
 */
@Configuration
@EnableWebSocket
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketConfigurer {

    private final LotteryWebSocketHandler lotteryWebSocketHandler;
    private final WsAuthInterceptor wsAuthInterceptor;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(lotteryWebSocketHandler, "/ws/lottery")
                .addInterceptors(wsAuthInterceptor)
                .setAllowedOrigins("*");    // 小程序无浏览器同源限制；Web 管理端调试用
    }
}
