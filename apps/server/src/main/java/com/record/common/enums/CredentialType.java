package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 登录标识凭证类型（sys_credential.credential_type）。
 * 密码不是凭证（是 sys_account.password_hash 账号属性），本枚举只描述"用什么标识找到你"。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum CredentialType implements CodeEnum {
    /** 手机号。 */
    PHONE(1),
    /** 邮箱（预留）。 */
    EMAIL(2),
    /** 用户名（管理后台登录用）。 */
    USERNAME(3);

    @EnumValue
    @JsonValue
    private final int code;

    CredentialType(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static CredentialType fromCode(int code) {
        for (CredentialType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown CredentialType code: " + code);
    }
}
