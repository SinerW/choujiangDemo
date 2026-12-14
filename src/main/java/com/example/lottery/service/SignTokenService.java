package com.example.lottery.service;

import lombok.Getter;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 扫码签到 token 服务（内存版）：token(UUID) -> 签到对象(activityCode + peopleCode) 映射。
 * 存储选型：本地 ConcurrentHashMap，不引 Redis——单机部署、token 寿命仅 3 分钟、
 * 丢失无损（重新生成即可），且与登录 TokenService 的内存模式保持一致。
 * 【升级路径】多实例部署时改成本类内部用 Redis（SETEX 3 分钟 + 双 key），对外方法签名不变。
 * 约定：一人一码——同一 活动+人员 重复签发时旧 token 立即作废；
 *       token 一次性消费（consume 用后即焚），防截图重放重复核销；
 *       过期条目靠消费时惰性清理，不设定时任务（3 分钟短命数据，残留量可忽略）。
 */
@Service
public class SignTokenService {

    /** token 有效期（秒）：现场签到码短命，过期作废重新生成 */
    private static final long EXPIRE_SECONDS = 180;

    /** token -> 签到负载 */
    private final Map<String, SignTokenPayload> tokenStore = new ConcurrentHashMap<>();

    /** activityCode:peopleCode -> token（反向索引：支持"一人一码"签发时顶掉旧 token） */
    private final Map<String, String> personIndex = new ConcurrentHashMap<>();

    /** 签发签到 token：同一人重复签发时旧 token 作废，保证一人同时只有一个有效码 */
    public String issue(String activityCode, String peopleCode) {
        String personKey = personKey(activityCode, peopleCode);
        String oldToken = personIndex.get(personKey);
        if (oldToken != null) {
            tokenStore.remove(oldToken);   // 旧码立即作废
        }
        String token = UUID.randomUUID().toString().replace("-", "");
        tokenStore.put(token, new SignTokenPayload(activityCode, peopleCode,
                System.currentTimeMillis() + EXPIRE_SECONDS * 1000));
        personIndex.put(personKey, token);
        return token;
    }

    /** 校验并消费 token：无效/已过期返回 empty；有效则用后即焚，防重复核销 */
    public Optional<SignTokenPayload> consume(String token) {
        SignTokenPayload payload = tokenStore.remove(token);
        if (payload == null) {
            return Optional.empty();
        }
        // 仅当反向索引仍指向本 token 时移除，避免误删该人重签后的新码索引
        personIndex.remove(personKey(payload.getActivityCode(), payload.getPeopleCode()), token);
        if (payload.getExpireAt() < System.currentTimeMillis()) {
            return Optional.empty();   // 已过期：同样焚毁，提示重新生成
        }
        return Optional.of(payload);
    }

    private String personKey(String activityCode, String peopleCode) {
        return activityCode + ":" + peopleCode;
    }

    /** token 有效期秒数（返回给前端倒计时展示用） */
    public static long getExpireSeconds() {
        return EXPIRE_SECONDS;
    }

    /** 签到 token 负载：每人 token 的"标识"就在这——绑定 活动+人员，签到时反查身份 */
    @Getter
    public static class SignTokenPayload {
        private final String activityCode;
        private final String peopleCode;
        /** 过期时间（毫秒时间戳） */
        private final long expireAt;

        public SignTokenPayload(String activityCode, String peopleCode, long expireAt) {
            this.activityCode = activityCode;
            this.peopleCode = peopleCode;
            this.expireAt = expireAt;
        }
    }
}
