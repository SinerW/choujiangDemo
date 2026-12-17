package com.example.lottery.http;

/**
 * HTTP 请求工具接口（结构对齐公司项目 wendang-mini 的 HttpClientService）。
 * 当前仅需 GET 请求，后续接入 access_token/小程序码时再按公司项目补 doPostJson 等方法。
 */
public interface HttpClientService {

    /**
     * get 请求
     *
     * @param url 完整请求路径
     * @return 响应报文
     */
    String doGet(String url);
}
