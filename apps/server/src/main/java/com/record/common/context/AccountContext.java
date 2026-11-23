package com.record.common.context;

/**
 * 当前账号请求上下文（ThreadLocal）。
 * 由 JwtAuthenticationFilter 在每个请求开始时写入，finally 中清除。
 * accountId 即 sys_account.id；业务侧统一以 accountId 为主语（D1 账号模型重构）。
 */
public final class AccountContext {

    private static final ThreadLocal<Long> ACCOUNT_ID_HOLDER = new ThreadLocal<>();
    private static final ThreadLocal<String> DEVICE_ID_HOLDER = new ThreadLocal<>();
    private static final ThreadLocal<String> SESSION_ID_HOLDER = new ThreadLocal<>();

    private AccountContext() {
    }

    public static void set(Long accountId, String deviceId, String sessionId) {
        ACCOUNT_ID_HOLDER.set(accountId);
        DEVICE_ID_HOLDER.set(deviceId);
        SESSION_ID_HOLDER.set(sessionId);
    }

    public static Long getAccountId() {
        return ACCOUNT_ID_HOLDER.get();
    }

    public static String getDeviceId() {
        return DEVICE_ID_HOLDER.get();
    }

    public static String getSessionId() {
        return SESSION_ID_HOLDER.get();
    }

    public static void clear() {
        ACCOUNT_ID_HOLDER.remove();
        DEVICE_ID_HOLDER.remove();
        SESSION_ID_HOLDER.remove();
    }
}
