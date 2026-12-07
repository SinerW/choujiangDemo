package com.example.lottery.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一 WebSocket 消息协议（前后端据此渲染）：
 * { "type": "ASSIGN", "awardId": 1, "data": ... }
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Message<T> {

    private String type;    // 见 {@link MessageType}
    private Long awardId;   // 关联奖项，心跳消息为 null
    private T data;         // 载荷，结构由 type 决定

    public static <T> Message<T> of(MessageType type, Long awardId, T data) {
        return new Message<>(type.name(), awardId, data);
    }
}
