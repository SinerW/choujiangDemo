package com.example.lottery.common;

/**
 * WebSocket 消息类型枚举。
 * 心跳：客户端发 PING，服务端回 PONG。
 */
public enum MessageType {
    PING,
    PONG,
    /** 开启一轮：广播，data = {awardId, roundNo, onlineCount} */
    DRAW_START,
    /** 号码分配：定向推送，data = 自己的号码，如 "007" */
    ASSIGN,
    /** 中奖结果：广播，data = {number, openid, roundNo}，前端据此高亮 */
    DRAW_RESULT,
    /** 问卷开题：广播，data = {activityCode, problemCode, problemName, problemNo, problemNum}，小程序收到后提示用户并引导答题 */
    PROBLEM_START,
    /** 问卷个人得票：定向推送，data = {problemCode, peopleCode, rankCount, resultCount, votes[]}，题目关闭统计后逐人推送 */
    PROBLEM_RESULT
}
