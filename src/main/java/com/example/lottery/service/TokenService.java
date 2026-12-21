package com.example.lottery.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 简易 token 服务：token(UUID) -> openid 的内存映射，带 12 小时过期 + 定时清理。
 * 登录入口在 CommonController（真实微信 jscode2session 换 openid 后调本类签发）。
 * 【可升级点】多实例部署时 tokenStore 换 Redis（expire 天然支持过期），签发/校验逻辑不变。
 */
@Service
public class TokenService {

    /** token 有效期：12 小时，覆盖单场活动从签到到结束的全过程 */
    private static final long TTL_MS = 12 * 60 * 60 * 1000L;

    /** token -> 签发记录（openid + 签发时间）；过期后由校验惰性删除、定时任务兜底清扫 */
    private final Map<String, Entry> tokenStore = new ConcurrentHashMap<>();

    /** 签发 token（同 openid 重复签发时旧 token 有效到自然过期，不做互踢——活动场景重连频繁，互踢会引起抖动） */
    public String issue(String openid) {
        String token = UUID.randomUUID().toString().replace("-", "");
        tokenStore.put(token, new Entry(openid, System.currentTimeMillis()));
        return token;
    }

    /** 校验 token，返回 openid；不存在或已过期返回 empty */
    public Optional<String> validate(String token) {
        Entry entry = tokenStore.get(token);
        if (entry == null) {
            return Optional.empty();
        }
        if (System.currentTimeMillis() - entry.issueAt > TTL_MS) {
            tokenStore.remove(token);   // 惰性删除：校验时顺手清，不用等定时任务
            return Optional.empty();
        }
        return Optional.of(entry.openid);
    }

    /** 每 10 分钟清一次过期 token，保证 map 大小有上界 */
    @Scheduled(fixedDelay = 10 * 60 * 1000)
    public void cleanExpired() {
        long now = System.currentTimeMillis();
        tokenStore.values().removeIf(e -> now - e.issueAt > TTL_MS);
    }

    /** 签发记录（Java 8 无 record，用不可变小类） */
    private static final class Entry {
        final String openid;
        final long issueAt;

        Entry(String openid, long issueAt) {
            this.openid = openid;
            this.issueAt = issueAt;
        }
    }
}
