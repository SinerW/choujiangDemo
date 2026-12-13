package com.example.lottery.service;

import com.example.lottery.common.Message;
import com.example.lottery.common.MessageType;
import com.example.lottery.mapper.AwardMapper;
import com.example.lottery.model.Award;
import com.example.lottery.model.RoundState;
import com.example.lottery.websocket.WebSocketSessionRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 奖项服务：CRUD + 开启一轮（给在线用户分配号码并定向推送）。
 * 号码分配结果落内存 {@link #roundStates}，可通过 GET /round 查询。
 * 【占位实现】防作弊/防重复分配、分配记录落库，见 README 扩展点。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AwardService {

    private final AwardMapper awardMapper;
    private final WebSocketSessionRegistry sessionRegistry;

    @Value("${lottery.max-number:999}")
    private int maxNumber;

    /** awardId -> 当前轮次状态（内存态，重启即失） */
    private final Map<Long, RoundState> roundStates = new ConcurrentHashMap<>();

    /** 全局轮次序号，跨奖项递增 */
    private final AtomicInteger roundSeq = new AtomicInteger(0);

    // ---------- 奖项 CRUD ----------

    public Award create(Award award) {
        award.setStatus("IDLE");
        awardMapper.insert(award);   // 主键已回填到 award.id
        return award;
    }

    public List<Award> list() {
        return awardMapper.selectAll();
    }

    public void delete(Long id) {
        roundStates.remove(id);
        awardMapper.deleteById(id);
    }

    // ---------- 开启一轮 ----------

    /**
     * 开启一轮：为本轮所有在线用户顺序分配号码 001~N，逐人定向推送 ASSIGN。
     * 调用后新连上的用户不参与本轮（下一轮再分配），符合"每个奖项开始前分配"的业务。
     */
    public RoundState startRound(Long awardId) {
        Award award = awardMapper.selectById(awardId);
        if (award == null) {
            throw new IllegalArgumentException("奖项不存在: " + awardId);
        }

        Set<String> openids = sessionRegistry.onlineOpenids();
        if (openids.isEmpty()) {
            throw new IllegalStateException("当前无在线用户，无法开启本轮");
        }

        int roundNo = roundSeq.incrementAndGet();
        RoundState state = new RoundState(awardId, roundNo);
        int no = 0;
        for (String openid : openids) {
            state.getUserNumber().put(openid, formatNo(++no));
        }
        state.getRemainingNumbers().addAll(state.getUserNumber().values());
        roundStates.put(awardId, state);
        award.setStatus("DRAWING");
        awardMapper.updateById(award);

        // 先广播开启事件，再逐人推送自己的号码
        Map<String, Object> startData = new HashMap<>();
        startData.put("roundNo", roundNo);
        startData.put("onlineCount", openids.size());
        sessionRegistry.broadcast(Message.of(MessageType.DRAW_START, awardId, startData));

        state.getUserNumber().forEach((openid, number) ->
                sessionRegistry.sendToUser(openid, Message.of(MessageType.ASSIGN, awardId, number)));

        log.info("[抽奖] 奖项[{}]开启第{}轮，分配{}人", award.getName(), roundNo, openids.size());
        return state;
    }

    /** 查询某奖项当前轮的分配结果（管理端核对用） */
    public RoundState getRound(Long awardId) {
        RoundState state = roundStates.get(awardId);
        if (state == null) {
            throw new IllegalStateException("该奖项尚未开启任何一轮");
        }
        return state;
    }

    /** 标记奖项已抽完 */
    public void markFinished(Long awardId) {
        Award award = awardMapper.selectById(awardId);
        if (award != null) {
            award.setStatus("FINISHED");
            awardMapper.updateById(award);
        }
    }

    /** 号码格式化：1 -> "001" */
    private String formatNo(int no) {
        return String.format("%03d", no);
    }
}
