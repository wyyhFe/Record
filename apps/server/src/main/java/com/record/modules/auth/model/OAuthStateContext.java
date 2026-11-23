package com.record.modules.auth.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * OAuth state 上下文，写在 Redis 里，回调时根据 intent 分流。
 */
@Data
public class OAuthStateContext {

    /** 意图：登录 / 绑定 / 找回密码核验。 */
    private Intent intent;

    /** 绑定/找回意图下携带的当前账号 ID；登录意图下为 null。 */
    private Long accountId;

    /** 第三方平台：GITHUB / GOOGLE，便于回调时校验 path 是否被串改。 */
    private String provider;

    @JsonCreator
    public OAuthStateContext(@JsonProperty("intent") Intent intent,
                             @JsonProperty("accountId") Long accountId,
                             @JsonProperty("provider") String provider) {
        this.intent = intent;
        this.accountId = accountId;
        this.provider = provider;
    }

    public OAuthStateContext() {
    }

    public enum Intent {
        LOGIN,
        BIND,
        RESET_PASSWORD
    }
}
