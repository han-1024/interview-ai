package com.han.interview.common;

/**
 * 统一业务错误码枚举
 */
public enum ErrorCode {
    SUCCESS(0, "ok"),
    BAD_REQUEST(40000, "请求参数不合法"),
    UNAUTHORIZED(40100, "未登录或登录已过期"),
    FORBIDDEN(40300, "无权限访问"),
    NOT_FOUND(40400, "请求的数据不存在"),
    TOO_MANY_REQUESTS(42900, "操作过于频繁，请稍后再试"),
    QUOTA_EXHAUSTED(42901, "今日免费 AI 模拟面试额度已用完，请明日再来"),
    SYSTEM_ERROR(50000, "系统内部异常");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
