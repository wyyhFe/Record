package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 知识库分块任务类型（biz_knowledge_chunk_task.task_type）。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum ChunkTaskType implements CodeEnum {
    /** 解析文档。 */
    PARSE(1),
    /** 向量化入库。 */
    EMBED(2),
    /** 重建向量。 */
    REINDEX(3),
    /** 清理向量。 */
    DELETE_VECTOR(4);

    @EnumValue
    @JsonValue
    private final int code;

    ChunkTaskType(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static ChunkTaskType fromCode(int code) {
        for (ChunkTaskType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown ChunkTaskType code: " + code);
    }
}
