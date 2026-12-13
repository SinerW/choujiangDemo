package com.example.lottery.common;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 业务编码生成器：{前缀}{yyyyMMddHHmmss}{4位随机}，如 EMP20261211143025K7M3。
 * 用途：新建记录未传编码时的自动兜底，前缀按业务传入（EMP 员工 / VST 访客…）。
 * 注意：本方法只保证高概率不重复，强唯一仍靠库里唯一索引 + Service 层防重校验。
 */
public final class CodeGenerator {

    /** 时间段格式：秒级，肉眼可读 */
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    /** 时间段长度：yyyyMMddHHmmss 共 14 位 */
    private static final int TIME_LEN = 14;
    /** 随机位字符集：去掉易混淆的 0/O、1/I，方便人工核对录入 */
    private static final String RANDOM_CHARS = "23456789ABCDEFGHJKMNPQRSTUVWXYZ";
    /** 随机位长度：同一秒内约 92 万组合，内部系统够用 */
    private static final int RANDOM_LEN = 4;

    private CodeGenerator() {
    }

    /**
     * 生成业务编码。
     *
     * @param prefix 业务前缀，如 EMP（员工）、VST（访客）
     * @return 前缀 + 14位时间 + 4位随机，共 prefix.length() + 18 位
     */
    public static String generate(String prefix) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        StringBuilder sb = new StringBuilder(prefix.length() + TIME_LEN + RANDOM_LEN);
        sb.append(prefix).append(LocalDateTime.now().format(TIME_FMT));
        for (int i = 0; i < RANDOM_LEN; i++) {
            sb.append(RANDOM_CHARS.charAt(random.nextInt(RANDOM_CHARS.length())));
        }
        return sb.toString();
    }
}
