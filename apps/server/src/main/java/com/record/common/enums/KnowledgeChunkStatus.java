package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 知识库分块状态（biz_knowledge_chunk.status）。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum KnowledgeChunkStatus implements CodeEnum {
    /** 待向量化。 */
    PENDING(1),
    /** 已向量化。 */
    VECTORIZED(2),
    /** 失败（error_message 记录原因）。 */
    FAILED(3);

    @EnumValue
    @JsonValue
    private final int code;

    KnowledgeChunkStatus(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static KnowledgeChunkStatus fromCode(int code) {
        for (KnowledgeChunkStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown KnowledgeChunkStatus code: " + code);
    }
}
