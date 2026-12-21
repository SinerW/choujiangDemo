package com.example.lottery.service;

import com.example.lottery.common.Message;
import com.example.lottery.common.MessageType;
import com.example.lottery.model.UnActivityProblem;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 当前问卷题状态（内存态，单机版）：记录最近一次推送的 PROBLEM_START 题目。
 * 作用：推送时人不在线（晚登录/断线重连）的用户，连接建立后自动补发，不错过"现在要填哪道题"。
 * 只保留一个全局槽位：同时跟踪一场活动的一道题，新推送覆盖旧推送；问卷关闭时清空。
 * 【单机版】多实例部署时此状态需下沉 Redis（与 WebSocketSessionRegistry 同一批升级）。
 */
@Component
public class ProblemPushState {

    /** 最近一次推送的题目（volatile：推送线程写、WS 连接线程读，保证可见性） */
    private volatile UnActivityProblem current;

    /**
     * 记录当前题并生成广播消息。
     * 推送入口与连接补发共用本方法产出的 payload 结构，保证两种来源的消息完全一致。
     */
    public Message<Map<String, Object>> record(UnActivityProblem problem) {
        this.current = problem;
        return Message.of(MessageType.PROBLEM_START, null, toData(problem));
    }

    /** 当前题对应的补发消息；无记录返回 null，调用方自行判断不发送 */
    public Message<Map<String, Object>> currentMessage() {
        UnActivityProblem problem = current;
        return problem == null ? null : Message.of(MessageType.PROBLEM_START, null, toData(problem));
    }

    /** 问卷关闭时清空对应活动的当前题，避免关闭后还向新连接用户推送答题提示 */
    public void clearIfActivity(String activityCode) {
        UnActivityProblem problem = current;
        if (problem != null && activityCode != null && activityCode.equals(problem.getActivityCode())) {
            current = null;
        }
    }

    /** 推送 payload：够小程序提示 + 跳答题页，题目详情由客户端走 REST 拉取 */
    private static Map<String, Object> toData(UnActivityProblem problem) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("activityCode", problem.getActivityCode());
        data.put("problemCode", problem.getProblemCode());
        data.put("problemName", problem.getProblemName());
        data.put("problemNo", problem.getProblemNo());
        data.put("problemNum", problem.getProblemNum());
        return data;
    }
}
