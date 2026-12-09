package com.record.internal.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

/**
 * 内部接口：区间日记摘要（周报/月报聚合用）。
 * <p>只回摘要不回全文，避免把长正文塞进 LLM 上下文。</p>
 */
@Data
@Builder
@Schema(description = "区间日记摘要")
public class InternalDiarySummaryVO {

    @Schema(description = "日记 ID")
    private Long id;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "正文摘要（≤200 字）")
    private String summary;

    @Schema(description = "记录日期")
    private LocalDate recordDate;

    @Schema(description = "心情")
    private String mood;

    @Schema(description = "天气")
    private String weather;
}
