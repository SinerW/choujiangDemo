package com.example.lottery.websocket;

import com.example.lottery.common.Message;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 在线连接注册表：openid -> session 双向绑定，并提供定向推送 / 广播能力。
 * 【单机版】多实例部署时，这里要换成 Redis pub/sub 扇出，见 README 升级项。
 */
@Slf4j
@Component
public class WebSocketSessionRegistry {

    private final ObjectMapper objectMapper = new ObjectMapper();

    /** openid -> session（已用 ConcurrentDecorator 包装，保证 send 线程安全） */
    private final Map<String, WebSocketSession> userSessions = new ConcurrentHashMap<>();

    /** sessionId -> openid，用于连接断开时反查清理 */
    private final Map<String, String> sessionUser = new ConcurrentHashMap<>();

    /** 建立连接：同一用户重复连接时顶掉旧 session（以最新为准） */
    public void register(String openid, WebSocketSession rawSession) {
        WebSocketSession session = new ConcurrentWebSocketSessionDecorator(rawSession, 5_000, 256 * 1024);
        WebSocketSession old = userSessions.put(openid, session);
        if (old != null) {
            sessionUser.remove(old.getId());
            closeQuietly(old);
        }
        sessionUser.put(session.getId(), openid);
        log.info("[WS] 上线 openid={}，当前在线={}", openid, userSessions.size());
    }

    /** 连接断开：清理双向映射 */
    public void unregister(WebSocketSession session) {
        String openid = sessionUser.remove(session.getId());
        if (openid != null) {
            userSessions.remove(openid, session);
            log.info("[WS] 下线 openid={}，当前在线={}", openid, userSessions.size());
        }
    }

    /** 当前在线用户 openid 集合 */
    public Set<String> onlineOpenids() {
        return Collections.unmodifiableSet(userSessions.keySet());
    }

    public int onlineCount() {
        return userSessions.size();
    }

    /** 定向推送：推给指定用户 */
    public void sendToUser(String openid, Message<?> msg) {
        WebSocketSession session = userSessions.get(openid);
        if (session == null || !session.isOpen()) {
            log.warn("[WS] 推送失败(不在线) openid={} type={}", openid, msg.getType());
            return;
        }
        doSend(session, msg);
    }

    /** 全体广播 */
    public void broadcast(Message<?> msg) {
        userSessions.values().forEach(s -> doSend(s, msg));
        log.info("[WS] 广播 type={} 目标数={}", msg.getType(), userSessions.size());
    }

    private void doSend(WebSocketSession session, Message<?> msg) {
        try {
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(msg)));
        } catch (IOException e) {
            log.error("[WS] 发送异常 type={}", msg.getType(), e);
        }
    }

    private void closeQuietly(WebSocketSession session) {
        try {
            session.close();
        } catch (IOException ignored) {
        }
    }
}
