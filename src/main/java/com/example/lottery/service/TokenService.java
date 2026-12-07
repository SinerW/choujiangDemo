package com.example.lottery.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 简易 token 服务：token(UUID) -> openid 的内存映射。
 * 【占位实现】
 *  1. 真实微信登录：用 code 调 https://api.weixin.qq.com/sns/jscode2session 换 openid，
 *     替换 LoginController 里的 mock 分支即可，本类不用动；
 *  2. 升级 JWT：签发/校验逻辑收在本类，实现成无状态后可去掉 tokenStore。
 */
@Service
public class TokenService {

    /** token -> openid */
    private final Map<String, String> tokenStore = new ConcurrentHashMap<>();

    @Value("${lottery.dev-mock-login:true}")
    private boolean devMockLogin;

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

    /** 开发期是否允许模拟登录（生产置 false） */
    public boolean isDevMockLogin() {
        return devMockLogin;
    }
}
