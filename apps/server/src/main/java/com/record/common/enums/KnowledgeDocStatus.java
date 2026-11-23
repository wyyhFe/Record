package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 知识库文档处理状态（biz_knowledge_document.status）。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum KnowledgeDocStatus implements CodeEnum {
    /** 待解析。 */
    PENDING(1),
    /** 解析中。 */
    PARSING(2),
    /** 已向量化。 */
    VECTORIZED(3),
    /** 失败（error_message 记录原因）。 */
    FAILED(4);

    @EnumValue
    @JsonValue
    private final int code;

    KnowledgeDocStatus(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static KnowledgeDocStatus fromCode(int code) {
        for (KnowledgeDocStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown KnowledgeDocStatus code: " + code);
    }
}
