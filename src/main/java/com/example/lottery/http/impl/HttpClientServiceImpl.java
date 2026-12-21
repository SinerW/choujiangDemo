package com.example.lottery.http.impl;

import com.example.lottery.http.HttpClientService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * RestTemplate 请求实现（结构对齐公司项目 wendang-mini 的 HttpClientServiceImpl）。
 */
@Slf4j
@Component
public class HttpClientServiceImpl implements HttpClientService {

    private RestTemplate restTemplate;

    @Autowired
    public void setRestTemplate(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @Override
    public String doGet(String url) {
        log.info("当前请求的路径[{}]", url);
        return restTemplate.exchange(url, HttpMethod.GET, null, String.class).getBody();
    }

    @Override
    public byte[] doPostJson(String url, Object json) {
        log.info("当前请求的路径[{}]", url);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(json, headers), byte[].class).getBody();
    }
}
