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

    /**
     * 发起登录的设备 UUID。
     * 授权与回调都是浏览器跳转，带不了 X-Client-Device 头，只能由前端塞进 authorize 查询参数、经 state 带回；
     * 缺省为 null（旧 state 或未传），此时退回后端随机生成。
     */
    private String deviceId;

    /** 设备平台名 WEB / ADMIN / ANDROID，回调时解析成 DevicePlatform；缺省 null。 */
    private String platform;

    /** 设备展示名（写入 sys_device.device_name）；缺省 null。 */
    private String deviceName;

    @JsonCreator
    public OAuthStateContext(@JsonProperty("intent") Intent intent,
                             @JsonProperty("accountId") Long accountId,
                             @JsonProperty("provider") String provider,
                             @JsonProperty("client") Client client,
                             @JsonProperty("deviceId") String deviceId,
                             @JsonProperty("platform") String platform,
                             @JsonProperty("deviceName") String deviceName) {
        this.intent = intent;
        this.accountId = accountId;
        this.provider = provider;
        this.client = client == null ? Client.WEB : client;
        this.deviceId = deviceId;
        this.platform = platform;
        this.deviceName = deviceName;
    }

    /** 不携带设备标识的意图（绑定 / 找回密码）：设备只在登录意图下有意义。 */
    public OAuthStateContext(Intent intent, Long accountId, String provider, Client client) {
        this(intent, accountId, provider, client, null, null, null);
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
