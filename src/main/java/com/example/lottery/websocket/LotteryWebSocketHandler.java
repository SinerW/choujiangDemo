package com.example.lottery.websocket;

import com.example.lottery.common.Message;
import com.example.lottery.common.MessageType;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.HashMap;
import java.util.Map;

/**
 * 抽奖长连接处理器：/ws/lottery?token=xxx
 * 鉴权不在本类 —— 握手阶段由 {@link WsAuthInterceptor} 校验 token，
 * 通过后 openid 已写入 session attributes（key: openid）。
 */
@Slf4j
@Component
public class LotteryWebSocketHandler extends TextWebSocketHandler {

    public static final String ATTR_OPENID = "openid";

    private final WebSocketSessionRegistry registry;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public LotteryWebSocketHandler(WebSocketSessionRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String openid = (String) session.getAttributes().get(ATTR_OPENID);
        registry.register(openid, session);
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage text) throws Exception {
        Message<?> msg;
        try {
            msg = objectMapper.readValue(text.getPayload(), Message.class);
        } catch (Exception e) {
            log.warn("[WS] 非法消息 payload={}", text.getPayload());
            return;
        }
        // 心跳：客户端定期发 {"type":"PING"}，服务端回 PONG 维持链路
        if (msg.getType() != null && MessageType.PING.name().equals(msg.getType())) {
            Map<String, Object> pongData = new HashMap<>();
            pongData.put("ts", System.currentTimeMillis());
            registry.sendToUser((String) session.getAttributes().get(ATTR_OPENID),
                    Message.of(MessageType.PONG, null, pongData));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        registry.unregister(session);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable e) {
        log.warn("[WS] 传输异常 openid={}", session.getAttributes().get(ATTR_OPENID), e);
        registry.unregister(session);
    }
}
