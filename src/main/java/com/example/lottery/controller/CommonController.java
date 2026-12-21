package com.example.lottery.controller;

import com.example.lottery.common.ApiResult;
import com.example.lottery.common.SnowflakeUtil;
import com.example.lottery.config.MiniConfig;
import com.example.lottery.http.HttpClientService;
import com.example.lottery.service.TokenService;
import com.example.lottery.service.WxAccessTokenService;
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

import java.io.IOException;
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
public class CommonController {

    private final TokenService tokenService;
    private final WxAccessTokenService wxAccessTokenService;
    private final MiniConfig miniConfig;
    private final HttpClientService httpClientService;
    private final ObjectMapper objectMapper;

    /** jscode2session URL 模板，占位符 APPID/SECRET/JSCODE，见 application.yaml 的 wx.openId */
    @Value("${wx.openId}")
    private String openIdUrl;

    /** getwxacodeunlimit URL 模板，占位符 ACCESSTOKEN，见 application.yaml 的 wx.unlimited */
    @Value("${wx.unlimited}")
    private String unlimitedUrl;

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
     * 生成小程序码（业务逻辑对齐公司项目 WebController.createQrCode）。
     * 请求体是任意参数 map：scene 必传，page 及其他微信支持的字段（env_version/width/auto_color/line_color...）
     * 有啥传啥、整体透传——所以收 Map 而不是固定 DTO，微信侧新增参数无需改后端。
     * token 失效（40001/42001）时自动强刷 access_token 并重试一次。
     * 成功返回图片 byte[]（经 Jackson 序列化为 base64 字符串，前端用 data:image/png;base64, 拼接展示）。
     */
    @PostMapping("/build/qrCode")
    public ApiResult<byte[]> buildQrCode(@RequestBody Map<String, Object> params) {
        log.info("[小程序码] 请求参数: {}", params);

        String accessToken = wxAccessTokenService.getAccessToken();
        if (accessToken == null || accessToken.isEmpty()) {
            return ApiResult.fail("小程序码生成失败");
        }

        byte[] data = callQrCode(accessToken, params);
        if (data == null) {
            return ApiResult.fail("小程序码生成失败，请稍后重试");
        }

        // token 失效自愈：缓存的 token 被微信作废（同 appid 多处取 token 被挤掉等）时，
        // 强刷一次再重试，只重试一次防止死循环
        if (isTokenError(data)) {
            log.warn("[小程序码] access_token 失效，强刷后重试一次");
            accessToken = wxAccessTokenService.refreshAccessToken();
            if (accessToken == null || accessToken.isEmpty()) {
                return ApiResult.fail("小程序码生成失败");
            }
            data = callQrCode(accessToken, params);
            if (data == null) {
                return ApiResult.fail("小程序码生成失败，请稍后重试");
            }
        }

        // 成功时微信返回图片流（PNG 头非 '{'），失败时返回 {"errcode":...,"errmsg":...} JSON 报文
        if (data.length > 0 && data[0] == '{') {
            try {
                WxQrError error = objectMapper.readValue(data, WxQrError.class);
                log.warn("[小程序码] 微信返回错误 errcode={} errmsg={}", error.getErrcode(), error.getErrmsg());
                return ApiResult.fail("小程序码生成失败: " + error.getErrmsg());
            } catch (IOException e) {
                log.error("[小程序码] 解析微信错误响应失败: {}", new String(data), e);
                return ApiResult.fail("小程序码生成失败");
            }
        }
        return ApiResult.ok(data);
    }

    /** 调微信 getwxacodeunlimit；网络异常返回 null，由调用方统一按失败处理 */
    private byte[] callQrCode(String accessToken, Map<String, Object> params) {
        String url = unlimitedUrl.replace("ACCESSTOKEN", accessToken);
        try {
            return httpClientService.doPostJson(url, params);
        } catch (RestClientException e) {
            log.error("[小程序码] 请求微信 getwxacodeunlimit 失败", e);
            return null;
        }
    }

    /** 是否为 token 失效类错误：40001 凭证不合法（被新 token 挤掉）/ 42001 token 已过期 */
    private boolean isTokenError(byte[] data) {
        if (data.length == 0 || data[0] != '{') {
            return false;
        }
        try {
            WxQrError error = objectMapper.readValue(data, WxQrError.class);
            return error.getErrcode() != null
                    && (error.getErrcode() == 40001 || error.getErrcode() == 42001);
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * 获取纯数字雪花 ID（对齐公司项目 /getNewSnowId）。
     * 用途：前端生成小程序码前先调本接口拿雪花，把雪花原样当 scene 传给 /api/build/qrCode——
     * 纯数字天然满足微信 scene 的字符集要求（数字/英文），扫码进入后凭它反查业务数据。
     * 返回 String 而不是数字：雪花 18~19 位超出 JS Number 安全整数范围（2^53），
     * 以 JSON 数字返回会丢精度，前端须全程按字符串处理。
     */
    @PostMapping("/getSnowId")
    public ApiResult<String> getSnowId() {
        try {
            return ApiResult.ok(String.valueOf(SnowflakeUtil.getId()));
        } catch (RuntimeException e) {
            // 时钟回拨等极端情况：拒绝出号，统一走 ApiResult 失败结构而不是 500
            log.error("[雪花] 生成失败", e);
            return ApiResult.fail("雪花ID生成失败: " + e.getMessage());
        }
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
     * getwxacodeunlimit 错误响应（非实体类，作为 controller 静态内部类）。
     * 请求失败时微信返回该 JSON 报文；ignoreUnknown：补齐 fastjson 默认忽略未知字段的行为。
     */
    @Data
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class WxQrError {
        private Integer errcode;
        private String errmsg;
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
