package com.example.lottery.service;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 简易 token 服务：token(UUID) -> openid 的内存映射。
 * 登录入口在 LoginController（真实微信 jscode2session 换 openid 后调本类签发）。
 * 【可升级点】签发/校验逻辑收在本类，后续升级 JWT 实现成无状态后可去掉 tokenStore。
 */
@Service
public class TokenService {

    /** token -> openid */
    private final Map<String, String> tokenStore = new ConcurrentHashMap<>();

    /** 签发 token */
    public String issue(String openid) {
        String token = UUID.randomUUID().toString().replace("-", "");
        tokenStore.put(token, openid);
        return token;
    }

    /** 校验 token，返回 openid；无效返回 empty */
    public Optional<String> validate(String token) {
        return Optional.ofNullable(tokenStore.get(token));
    }
}
