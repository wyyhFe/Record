package com.record.internal.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 内部接口：打卡任务区间统计（周报/月报聚合用）。
 */
@Data
@Builder
@Schema(description = "打卡任务区间统计")
public class InternalCheckinStatVO {

    @Schema(description = "任务名")
    private String taskName;

    @Schema(description = "区间内打卡天数")
    private long completedDays;

    @Schema(description = "区间总天数")
    private long totalDays;

    @Schema(description = "完成率（0~1，两位小数）")
    private double completionRate;
}
