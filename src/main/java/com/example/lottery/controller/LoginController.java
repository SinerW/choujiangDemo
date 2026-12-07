package com.example.lottery.controller;

import com.example.lottery.common.ApiResult;
import com.example.lottery.service.TokenService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 登录接口（开发期模拟版）。
 * 【占位实现】真实微信登录：
 *   1. 小程序 wx.login() 拿到 code；
 *   2. 后端拿 code + appid + secret 调
 *      https://api.weixin.qq.com/sns/jscode2session 换 openid/session_key；
 *   3. 其余流程（签发 token）复用本类逻辑，只需替换 mock 分支。
 */
@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class LoginController {

    private final TokenService tokenService;

    @PostMapping("/login")
    public ApiResult<Map<String, Object>> login(@RequestBody LoginReq req) {
        String openid;
        if (tokenService.isDevMockLogin()) {
            // 开发期：code 随便传，openid 用 mockOpenid 或随机生成，便于多端联调
            openid = (req.getMockOpenid() == null || req.getMockOpenid().isEmpty())
                    ? "mock_" + UUID.randomUUID().toString().substring(0, 8)
                    : req.getMockOpenid();
        } else {
            // TODO 真实实现：code2session 换 openid（需配置 appid/secret）
            return ApiResult.fail("真实微信登录未接入，请将 lottery.dev-mock-login 置为 true");
        }

        String token = tokenService.issue(openid);
        log.info("[登录] openid={} 已签发 token", openid);

        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("openid", openid);
        return ApiResult.ok(data);
    }

    @Data
    public static class LoginReq {
        /** 小程序 wx.login() 的 code，开发期可不传 */
        private String code;
        /** 开发期指定 openid，便于固定身份联调；不传则随机 */
        private String mockOpenid;
    }
}
