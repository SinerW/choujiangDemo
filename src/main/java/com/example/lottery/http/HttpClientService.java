package com.example.lottery.http;

/**
 * HTTP 请求工具接口（结构对齐公司项目 wendang-mini 的 HttpClientService）。
 */
public interface HttpClientService {

    /**
     * get 请求
     *
     * @param url 完整请求路径
     * @return 响应报文
     */
    String doGet(String url);

    /**
     * json 请求，响应按原始字节返回。
     * 用于响应不是普通 JSON 文本的接口，如微信 getwxacodeunlimit：
     * 成功返回图片二进制，失败返回 JSON 错误报文，由调用方按响应内容判断。
     *
     * @param url  完整请求路径
     * @param json 请求体对象（RestTemplate 用 Jackson 序列化为 JSON）
     * @return 响应原始字节
     */
    byte[] doPostJson(String url, Object json);
}
