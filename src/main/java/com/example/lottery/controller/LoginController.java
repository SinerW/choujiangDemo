package com.example.lottery.controller;

import com.example.lottery.common.ApiResult;
import com.example.lottery.config.MiniConfig;
import com.example.lottery.http.HttpClientService;
import com.example.lottery.service.TokenService;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;

import java.util.HashMap;
import java.util.Map;

/**
 * 登录接口（真实微信对接，与公司项目 wendang-mini 的获取方式一致）。
 * 流程：
 *   1. 小程序 wx.login() 拿到 code；
 *   2. 后端用 wx.openId 的 URL 模板替换 APPID/SECRET/JSCODE，doGet 请求
 *      https://api.weixin.qq.com/sns/jscode2session 换 openid；
 *   3. 用 openid 签发本系统 token 返回。
 */
@Slf4j
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class LoginController {

    private final TokenService tokenService;
    private final MiniConfig miniConfig;
    private final HttpClientService httpClientService;
    private final ObjectMapper objectMapper;

    /** jscode2session URL 模板，占位符 APPID/SECRET/JSCODE，见 application.yaml 的 wx.openId */
    @Value("${wx.openId}")
    private String openIdUrl;

    @PostMapping("/wx/getOpenId")
    public ApiResult<Map<String, Object>> login(@RequestBody LoginReq req) {
        if (req.getCode() == null || req.getCode().isEmpty()) {
            return ApiResult.fail("code 不能为空，请先在小程序端调用 wx.login()");
        }

        // 与公司项目一致：URL 模板替换 APPID/SECRET/JSCODE 后 doGet 请求 jscode2session
        String url = openIdUrl.replace("APPID", miniConfig.getAppid())
                .replace("SECRET", miniConfig.getAppSecret())
                .replace("JSCODE", req.getCode());
        WxSession session;
        String result = null;
        try {
            result = httpClientService.doGet(url);
            log.info("[登录] jscode2session 返回: {}", result);
            session = objectMapper.readValue(result, WxSession.class);
        } catch (RestClientException e) {
            log.error("[登录] 请求微信 jscode2session 失败", e);
            return ApiResult.fail("微信登录请求异常，请稍后重试");
        } catch (JsonProcessingException e) {
            log.error("[登录] 解析 jscode2session 响应失败: {}", result, e);
            return ApiResult.fail("微信登录响应解析异常");
        }

        // 微信侧失败时返回 errcode/errmsg；成功时只返回 openid/session_key/unionid
        if (session.getErrcode() != null && session.getErrcode() != 0) {
            log.warn("[登录] 微信登录失败 errcode={} errmsg={}", session.getErrcode(), session.getErrmsg());
            return ApiResult.fail("微信登录失败: " + session.getErrmsg());
        }
        String openid = session.getOpenid();
        if (openid == null || openid.isEmpty()) {
            return ApiResult.fail("微信登录失败: 未获取到 openid");
        }

        String token = tokenService.issue(openid);
        log.info("[登录] openid={} 已签发 token", openid);

        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("openid", openid);
        return ApiResult.ok(data);
    }

    /**
     * 登录请求体（仅 /api/login 使用；非实体类，不入 model 包，作为 controller 静态内部类）。
     * code 为小程序 wx.login() 返回的临时凭证，后端用它换 openid。
     */
    @Data
    @NoArgsConstructor
    public static class LoginReq {
        /** 小程序 wx.login() 的 code，必传 */
        private String code;
    }

    /**
     * jscode2session 响应（非实体类，作为 controller 静态内部类）。
     * ignoreUnknown：成功时微信还会返回 session_key 等字段，解析时忽略
     * （公司项目用 fastjson 默认忽略未知字段，Jackson 需显式声明）。
     */
    @Data
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class WxSession {
        private String openid;
        private String unionid;
        private Integer errcode;
        private String errmsg;
    }
}
