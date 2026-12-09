package com.record.internal.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

/**
 * 内部接口：即将到来的纪念日（周报/月报聚合用）。
 */
@Data
@Builder
@Schema(description = "即将到来的纪念日")
public class InternalMemorialUpcomingVO {

    @Schema(description = "标题")
    private String title;

    @Schema(description = "纪念日日期（按今年推算）")
    private LocalDate memorialDate;

    @Schema(description = "距今天数（0=今天）")
    private long daysUntil;

    @Schema(description = "是否每年重复")
    private Boolean annualRepeat;
}
