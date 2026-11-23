package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 知识库文档来源（biz_knowledge_document.source_type）。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum KnowledgeSourceType implements CodeEnum {
    /** 文件上传。 */
    UPLOAD(1),
    /** URL 抓取。 */
    URL(2),
    /** 手动粘贴文本。 */
    MANUAL(3);

    @EnumValue
    @JsonValue
    private final int code;

    KnowledgeSourceType(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static KnowledgeSourceType fromCode(int code) {
        for (KnowledgeSourceType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown KnowledgeSourceType code: " + code);
    }
}
