package com.record.common.constant;

public final class RedisKeyConstants {

    /** 多端会话：完整 key = ACCOUNT_SESSION + {accountId} + ":" + {deviceId}，Hash(sid + refreshToken)。 */
    public static final String ACCOUNT_SESSION = "record:session:";

    /** FIELD 名：会话 ID。 */
    public static final String SESSION_FIELD_SID = "sid";
    /** FIELD 名：refreshToken。 */
    public static final String SESSION_FIELD_REFRESH_TOKEN = "refreshToken";

    /** 找回密码 resetToken：完整 key = PASSWORD_RESET_TOKEN + {resetToken}，value = accountId。 */
    public static final String PASSWORD_RESET_TOKEN = "record:auth:password-reset:";

    /** 登录限流：完整 key = LOGIN_RATE_LIMIT + {ip} + ":" + {phone}，value = 计数。 */
    public static final String LOGIN_RATE_LIMIT = "record:auth:login-limit:";

    /** OAuth state 上下文（防 CSRF + 区分登录/绑定/找回意图）。完整 key 为 OAUTH_STATE + {state}。 */
    public static final String OAUTH_STATE = "record:oauth:state:";

    /** 天气实况缓存：完整 key = WEATHER_NOW + {adcode}，value = WeatherVO JSON（TTL 30 分钟）。 */
    public static final String WEATHER_NOW = "record:weather:now:";

    private RedisKeyConstants() {
    }
}
