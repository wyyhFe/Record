package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 客户端平台（sys_device.platform）。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum DevicePlatform implements CodeEnum {
    /** H5 用户端（lifeRecord-web）。 */
    WEB(1),
    /** 管理后台（lifeRecord-admin）。 */
    ADMIN(2),
    /** 安卓客户端（lifeRecord-android）。 */
    ANDROID(3),
    /** 桌面客户端（lifeRecord-desktop，Electron 壳）。 */
    DESKTOP(4);

    @EnumValue
    @JsonValue
    private final int code;

    DevicePlatform(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static DevicePlatform fromCode(int code) {
        for (DevicePlatform value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown DevicePlatform code: " + code);
    }
}
