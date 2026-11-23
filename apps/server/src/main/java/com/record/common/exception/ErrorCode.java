package com.record.common.exception;

import lombok.Getter;

@Getter
public enum ErrorCode {
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或登录已失效"),
    FORBIDDEN(403, "无权限访问"),
    NOT_FOUND(404, "资源不存在"),
    SYSTEM_ERROR(500, "系统异常，请稍后重试"),
    AUTH_ERROR(401, "认证失败"),

    // ==== 认证细分错误码（02-认证契约.md §错误码表）====
    AUTH_PARAM_ERROR(40001, "请求参数错误"),
    AUTH_PHONE_INVALID(40002, "手机号格式错误"),
    AUTH_PHONE_TAKEN(40003, "手机号已被注册"),
    AUTH_CREDENTIAL_INVALID(40004, "手机号或密码错误"),
    AUTH_ACCOUNT_DISABLED(40005, "账号已被禁用"),
    AUTH_WEAK_PASSWORD(40006, "密码强度不足（8-32 位，须包含字母和数字）"),
    AUTH_RATE_LIMITED(40007, "登录尝试过于频繁，请 10 分钟后再试"),
    AUTH_LAST_LOGIN_METHOD(40008, "不能解绑最后一种登录方式"),
    AUTH_TICKET_INVALID(40009, "oauthTicket/resetToken 无效或已过期"),
    AUTH_IDENTITY_TAKEN(40010, "该第三方身份已被其他账号绑定"),
    AUTH_RESET_MISMATCH(40011, "重置校验失败：手机号与第三方身份不匹配"),
    AUTH_REFRESH_INVALID(40102, "登录状态已失效，请重新登录"),
    AUTH_DEVICE_REVOKED(40103, "设备已被移除或禁用，请重新登录"),
    AUTH_MERGE_REQUIRED(40901, "该账号存在业务数据，需管理员在后台执行合并"),

    // ==== 业务模块兜底错误码 ====
    USER_ERROR(41010, "用户业务异常"),
    DIARY_ERROR(42010, "日记业务异常"),
    TAG_ERROR(43010, "标签业务异常"),
    LEDGER_ERROR(44010, "记账业务异常"),
    CHECKIN_ERROR(45010, "打卡业务异常"),
    MEMORIAL_ERROR(46010, "纪念日业务异常"),
    LOCATION_ERROR(47010, "定位业务异常"),
    FILE_ERROR(48010, "文件业务异常"),
    KNOWLEDGE_ERROR(49010, "知识库业务异常"),
    AI_ERROR(50010, "AI 业务异常"),
    AI_PROVIDER_NOT_BOUND(50011, "未绑定模型供应商"),
    BILL_MAIL_ERROR(51010, "账单邮件业务异常"),
    BILL_MAIL_PASSWORD_WRONG(51011, "解压码错误或 zip 文件损坏");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
