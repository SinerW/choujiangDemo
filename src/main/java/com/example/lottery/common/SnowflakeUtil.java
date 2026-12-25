package com.example.lottery.common;

import lombok.extern.slf4j.Slf4j;

import java.net.Inet4Address;
import java.net.UnknownHostException;
import java.util.Random;

/**
 * 雪花算法 ID 生成器（结构对齐公司项目 NewSnowUtil），纯数字 long，18~19 位。
 * 位分配（高位 -> 低位）：1 符号位(恒 0) + 41 时间戳 + 5 数据中心 + 5 机器 + 12 毫秒内序列。
 * 单机每毫秒最多 4096 个；数据中心/机器 id 按主机名/主机地址散列自动取 0~31，多实例无需手工配置。
 * 注意：START_TIME 必须是毫秒——公司版误用秒级时间戳，(毫秒-秒)<<22 靠符号位余量硬撑、
 * 2039 年会溢出变负数，这里修正为同一时刻的毫秒值，41 位毫秒可用约 69 年。
 */
@Slf4j
public final class SnowflakeUtil {

    /** 时间位长度 */
    private static final int TIME_LEN = 41;
    /** 数据中心位长度 */
    private static final int DATA_LEN = 5;
    /** 机器位长度 */
    private static final int WORK_LEN = 5;
    /** 毫秒内序列位长度 */
    private static final int SEQ_LEN = 12;
    /** 起始纪元（毫秒）：2022-03-16 15:29:44，与公司版同一时刻（公司版 1647396584 少了毫秒三位零） */
    private static final long START_TIME = 1647396584000L;
    /** 上一次生成 id 的时间戳 */
    private static long LAST_TIME_STAMP = -1L;
    /** 时间部分向左移动的位数 22 */
    private static final int TIME_LEFT_BIT = 64 - 1 - TIME_LEN;
    /** 数据中心 id（按主机名散列，0~31） */
    private static final long DATA_ID = getDataId();
    /** 机器 id（按主机地址散列，0~31） */
    private static final long WORK_ID = getWorkId();
    /** 数据中心 id 最大值 31 */
    private static final int DATA_MAX_NUM = ~(-1 << DATA_LEN);
    /** 机器 id 最大值 31 */
    private static final int WORK_MAX_NUM = ~(-1 << WORK_LEN);
    /** 随机取数据中心 id 的参数 32 */
    private static final int DATA_RANDOM = DATA_MAX_NUM + 1;
    /** 随机取机器 id 的参数 32 */
    private static final int WORK_RANDOM = WORK_MAX_NUM + 1;
    /** 数据中心 id 左移位数 17 */
    private static final int DATA_LEFT_BIT = TIME_LEFT_BIT - DATA_LEN;
    /** 机器 id 左移位数 12 */
    private static final int WORK_LEFT_BIT = DATA_LEFT_BIT - WORK_LEN;
    /** 上一次毫秒内序列值 */
    private static long LAST_SEQ = 0L;
    /** 毫秒内序列最大值 4095 */
    private static final long SEQ_MAX_NUM = ~(-1 << SEQ_LEN);

    private SnowflakeUtil() {
    }

    /**
     * 生成雪花 id。同一毫秒内序列满 4096 自旋等到下一毫秒；系统时钟回拨直接抛异常拒绝出号。
     * synchronized 静态锁对本项目并发量足够（抽奖场景每秒请求量远低于瓶颈）。
     */
    public synchronized static long getId() {
        long now = System.currentTimeMillis();

        // 当前时间小于上次生成时间说明时钟回拨，拒绝生成（否则可能出现重复 id）
        if (now < LAST_TIME_STAMP) {
            log.error("系统时间回拨，拒绝生成雪花 id：last={} now={}", LAST_TIME_STAMP, now);
            throw new RuntimeException("系统时间异常！");
        }

        if (now == LAST_TIME_STAMP) {
            LAST_SEQ = (LAST_SEQ + 1) & SEQ_MAX_NUM;
            // 毫秒内 4096 个序列用尽，自旋等到下一毫秒
            if (LAST_SEQ == 0) {
                now = nextMillis(LAST_TIME_STAMP);
            }
        } else {
            LAST_SEQ = 0;
        }

        LAST_TIME_STAMP = now;

        return ((now - START_TIME) << TIME_LEFT_BIT) | (DATA_ID << DATA_LEFT_BIT) | (WORK_ID << WORK_LEFT_BIT) | LAST_SEQ;
    }

    /** 自旋等待直到下一毫秒 */
    private static long nextMillis(long lastMillis) {
        long now = System.currentTimeMillis();
        while (now <= lastMillis) {
            now = System.currentTimeMillis();
        }
        return now;
    }

    /** 按主机名散列取数据中心 id（0~31）；取不到主机名时回退随机 */
    private static int getDataId() {
        try {
            return getHostId(Inet4Address.getLocalHost().getHostName(), DATA_MAX_NUM);
        } catch (UnknownHostException e) {
            return new Random().nextInt(DATA_RANDOM);
        }
    }

    /** 按主机地址散列取机器 id（0~31）；取不到主机地址时回退随机 */
    private static int getWorkId() {
        try {
            return getHostId(Inet4Address.getLocalHost().getHostAddress(), WORK_MAX_NUM);
        } catch (UnknownHostException e) {
            return new Random().nextInt(WORK_RANDOM);
        }
    }

    /** 字节累加散列取模，简单地把主机名/地址映射进 0~max */
    private static int getHostId(String str, int max) {
        byte[] bytes = str.getBytes();
        int sums = 0;
        for (int b : bytes) {
            sums += b;
        }
        return sums % (max + 1);
    }
}
