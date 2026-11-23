package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 知识库可见范围（biz_knowledge_base.visibility）。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum KnowledgeVisibility implements CodeEnum {
    /** 私有。 */
    PRIVATE(1),
    /** 公开。 */
    PUBLIC(2);

    @EnumValue
    @JsonValue
    private final int code;

    KnowledgeVisibility(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static KnowledgeVisibility fromCode(int code) {
        for (KnowledgeVisibility value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown KnowledgeVisibility code: " + code);
    }
}
