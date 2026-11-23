package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 日记位置来源。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum LocationSourceType implements CodeEnum {
    /** 定位获取（H5 端 = 浏览器 Geolocation / 腾讯 JS SDK）。 */
    CURRENT(1),
    /** 手动输入 / 地图选点。 */
    MANUAL(2);

    @EnumValue
    @JsonValue
    private final int code;

    LocationSourceType(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static LocationSourceType fromCode(int code) {
        for (LocationSourceType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown LocationSourceType code: " + code);
    }
}
