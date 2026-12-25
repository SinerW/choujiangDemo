package com.example.lottery.common;

import com.example.lottery.model.Activity;
import lombok.Getter;

/**
 * 奖品绑定活动冲突：目标奖品已绑定其他活动时由 PrizeService.bindActivity 抛出。
 * 与普通业务异常（IllegalArgumentException/IllegalStateException 只带 msg 字符串）的差异：
 * 本异常携带已绑定活动的完整信息，供 controller 组装进 ApiResult.data 结构化返回前端展示。
 */
@Getter
public class ActivityBoundException extends RuntimeException {

    /** 奖品当前已绑定的活动信息 */
    private final Activity activity;

    public ActivityBoundException(String message, Activity activity) {
        super(message);
        this.activity = activity;
    }
}
