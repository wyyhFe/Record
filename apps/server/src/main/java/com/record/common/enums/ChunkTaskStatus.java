package com.record.common.enums;

import com.baomidou.mybatisplus.annotation.EnumValue;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 知识库分块任务状态（biz_knowledge_chunk_task.status）。
 * 统一枚举标准（D17）：DB TINYINT（@EnumValue）= API JSON int（@JsonValue），全链路同一份 code。
 */
public enum ChunkTaskStatus implements CodeEnum {
    /** 待执行。 */
    PENDING(1),
    /** 执行中。 */
    RUNNING(2),
    /** 成功。 */
    SUCCESS(3),
    /** 失败（error_message 记录原因）。 */
    FAILED(4);

    @EnumValue
    @JsonValue
    private final int code;

    ChunkTaskStatus(int code) {
        this.code = code;
    }

    @Override
    public int getCode() {
        return code;
    }

    /** JSON 反序列化（int → enum）；查询参数绑定走 WebMvcConfig.ConverterFactory。 */
    @JsonCreator
    public static ChunkTaskStatus fromCode(int code) {
        for (ChunkTaskStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("Unknown ChunkTaskStatus code: " + code);
    }
}
