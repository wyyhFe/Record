package com.record.common.context;

/**
 * @deprecated 过渡期薄壳：委托 {@link AccountContext}。
 * 账号模型重构（D1）后 userId 语义 = accountId；全部业务调用点迁移到
 * AccountContext 后删除本类。
 */
@Deprecated
public final class UserContext {

    private UserContext() {
    }

    /**
     * 语义即 accountId（sys_account.id）。
     */
    public static Long getUserId() {
        return AccountContext.getAccountId();
    }

    public static String getSessionId() {
        return AccountContext.getSessionId();
    }
}
