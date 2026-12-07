package com.example.lottery.common;

import lombok.AllArgsConstructor;
import lombok.Data;

/** 统一 REST 返回结构 */
@Data
@AllArgsConstructor
public class ApiResult<T> {

    private int code;       // 0 成功，非 0 失败
    private String msg;
    private T data;

    public static <T> ApiResult<T> ok(T data) {
        return new ApiResult<>(0, "ok", data);
    }

    public static <T> ApiResult<T> ok() {
        return ok(null);
    }

    public static <T> ApiResult<T> fail(String msg) {
        return new ApiResult<>(1, msg, null);
    }
}
