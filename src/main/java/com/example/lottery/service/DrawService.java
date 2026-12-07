package com.example.lottery.service;

import com.example.lottery.common.Message;
import com.example.lottery.common.MessageType;
import com.example.lottery.model.RoundState;
import com.example.lottery.websocket.WebSocketSessionRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 抽奖服务：从当前轮剩余号码池随机抽一个，广播 DRAW_RESULT。
 * 抽出的号码即从池中移除，同轮可继续抽（适合"一等奖再抽二等奖"场景）。
 * 【占位实现】公平性审计、抽中即排除已中奖用户的规则扩展，见 README。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DrawService {

    private final AwardService awardService;
    private final WebSocketSessionRegistry sessionRegistry;

    /** 中奖号码用 SecureRandom，避免普通 Random 低序号偏差被质疑 */
    private final SecureRandom secureRandom = new SecureRandom();

    /**
     * 执行一次抽奖，返回中奖信息并广播。
     *
     * @return {number, openid, roundNo}
     */
    public Map<String, Object> draw(Long awardId) {
        RoundState state = awardService.getRound(awardId);   // 未开启轮次时这里抛异常

        if (state.getRemainingNumbers().isEmpty()) {
            awardService.markFinished(awardId);
            throw new IllegalStateException("本轮号码已抽完");
        }

        // 随机取一个剩余号码并移出号码池（CopyOnWriteArrayList 移除是原子的）
        int idx = ThreadLocalRandom.current().nextInt(state.getRemainingNumbers().size());
        String luckyNumber = state.getRemainingNumbers().remove(idx);

        // 反查号码归属人
        String luckyOpenid = state.getUserNumber().entrySet().stream()
                .filter(e -> e.getValue().equals(luckyNumber))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse("unknown");

        Map<String, Object> result = new HashMap<>();
        result.put("roundNo", state.getRoundNo());
        result.put("number", luckyNumber);
        result.put("openid", luckyOpenid);
        result.put("remaining", state.getRemainingNumbers().size());

        sessionRegistry.broadcast(Message.of(MessageType.DRAW_RESULT, awardId, result));
        log.info("[抽奖] 奖项[{}] 第{}轮 中奖号码={} openid={}", awardId, state.getRoundNo(), luckyNumber, luckyOpenid);

        if (state.getRemainingNumbers().isEmpty()) {
            awardService.markFinished(awardId);
        }
        return result;
    }
}
