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

    /** 发起端：WEB（H5） / ADMIN（管理后台），回调时据此选择前端回跳地址；旧 state 缺省按 WEB。 */
    private Client client = Client.WEB;

    @JsonCreator
    public OAuthStateContext(@JsonProperty("intent") Intent intent,
                             @JsonProperty("accountId") Long accountId,
                             @JsonProperty("provider") String provider,
                             @JsonProperty("client") Client client) {
        this.intent = intent;
        this.accountId = accountId;
        this.provider = provider;
        this.client = client == null ? Client.WEB : client;
    }

    public OAuthStateContext() {
    }

    public enum Intent {
        LOGIN,
        BIND,
        RESET_PASSWORD
    }

    public enum Client {
        /** H5 用户端。 */
        WEB,
        /** 管理后台。 */
        ADMIN
    }
}
