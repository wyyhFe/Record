package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 菜单类型（sys_menu.menu_type）。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum MenuType implements CodeEnum {
    /** 目录（仅路由分组，不渲染页面）。 */
    DIRECTORY(1),
    /** 页面（component 指向前端组件）。 */
    PAGE(2),
    /** 按钮 / 权限点（不进路由树，仅做鉴权）。 */
    BUTTON(3);

    @EnumValue
    @JsonValue
    private final int code;

    MenuType(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static MenuType fromCode(int code) {
        for (MenuType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown MenuType code: " + code);
    }
}
