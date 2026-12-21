package com.example.lottery.service;

import com.example.lottery.config.MiniConfig;
import com.example.lottery.http.HttpClientService;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * 微信全局 access_token 服务。
 * 用官方推荐的 stable_token 接口（POST JSON）代替旧 /cgi-bin/token：旧接口每次调用下发新 token
 * 并作废旧 token，同 appid 多端取 token 会互相挤掉，出现"刚才能用、突然 40001"；
 * stable_token 有效期内重复调用返回同一个 token，无此问题（此处有意偏离公司项目 wendang-mini 的旧取法）。
 * 缓存策略仿照 TokenService 用内存缓存（官方 7200s 有效期，留安全余量），单机部署够用。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WxAccessTokenService {

    /** 稳定版 access_token URL，见 application.yaml 的 wx.stableToken */
    @Value("${wx.stableToken}")
    private String stableTokenUrl;

    private final MiniConfig miniConfig;
    private final HttpClientService httpClientService;
    private final ObjectMapper objectMapper;

    /** 缓存时长与公司项目一致：官方 7200s，提前失效留安全余量 */
    private static final long CACHE_MILLIS = 3600 * 1000L;

    /** 缓存的 token 及获取时间；volatile 保证多请求下读到完整值，重复拉取一次无害 */
    private volatile String cachedToken;
    private volatile long cacheTime;

    /**
     * 获取 access_token，带缓存；获取失败返回 null（调用方用 isEmpty 判断）。
     */
    public String getAccessToken() {
        if (cachedToken != null && System.currentTimeMillis() - cacheTime < CACHE_MILLIS) {
            return cachedToken;
        }
        return refreshAccessToken();
    }

    /**
     * 绕过缓存强制向微信拉取并覆盖缓存。
     * 供调用方在业务接口返回 errcode=40001/42001（token 失效/过期）时自愈重试，
     * 避免缓存的死 token 拖到自然过期（最长 1 小时）。
     */
    public String refreshAccessToken() {
        // stable_token 是 POST JSON 接口：grant_type/appid/secret 放请求体而不是 URL
        Map<String, String> body = new HashMap<>();
        body.put("grant_type", "client_credential");
        body.put("appid", miniConfig.getAppid());
        body.put("secret", miniConfig.getAppSecret());

        String result = null;
        WxAccessToken token;
        try {
            // doPostJson 返回原始字节，此处响应是普通 JSON 文本，转字符串解析
            result = new String(httpClientService.doPostJson(stableTokenUrl, body), StandardCharsets.UTF_8);
            log.info("[access_token] stable_token 返回: {}", result);
            token = objectMapper.readValue(result, WxAccessToken.class);
        } catch (RestClientException | JsonProcessingException e) {
            log.error("[access_token] 获取失败: {}", result, e);
            return null;
        }

        // 微信侧失败时返回 errcode/errmsg；成功时只返回 access_token/expires_in
        if (token.getErrcode() != null && token.getErrcode() != 0) {
            log.warn("[access_token] 微信返回错误 errcode={} errmsg={}", token.getErrcode(), token.getErrmsg());
            return null;
        }
        if (token.getAccessToken() == null || token.getAccessToken().isEmpty()) {
            return null;
        }

        cachedToken = token.getAccessToken();
        cacheTime = System.currentTimeMillis();
        return cachedToken;
    }

    /**
     * access_token 响应（非实体类，作为 service 静态内部类）。
     * 微信返回 snake_case（access_token/expires_in），Jackson 默认驼峰映射需 @JsonProperty 指定；
     * ignoreUnknown：补齐公司项目 fastjson 默认忽略未知字段的行为。
     */
    @Data
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class WxAccessToken {
        @JsonProperty("access_token")
        private String accessToken;
        @JsonProperty("expires_in")
        private Integer expiresIn;
        private Integer errcode;
        private String errmsg;
    }
}
