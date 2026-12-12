package com.record.common.context;

/**
 * @deprecated 过渡期薄壳：委托 {@link AccountContext}。
 * 新代码直接使用 AccountContext。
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
