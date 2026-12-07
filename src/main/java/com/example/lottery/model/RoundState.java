package com.example.lottery.model;

import lombok.Data;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 某奖项当前一轮的内存状态（纯内存，重启即失）。
 * 【占位实现】后续持久化：把 userNumber 落表 t_draw_round，见 README 扩展点。
 */
@Data
public class RoundState {

    private Long awardId;
    private int roundNo;

    /** openid -> 号码（"001"~"999"），分配结果可查询 */
    private final Map<String, String> userNumber = new ConcurrentHashMap<>();

    /** 尚未抽中的号码池，抽奖时从中随机取一个并移除（支持同一轮多次抽奖，抽出即离池） */
    private final List<String> remainingNumbers = new CopyOnWriteArrayList<>();

    public RoundState(Long awardId, int roundNo) {
        this.awardId = awardId;
        this.roundNo = roundNo;
    }
}
