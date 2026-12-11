package com.record.modules.diary.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 足迹统计（顶部统计条）。
 * <p>前三个是整个账号的全量口径，filteredCount 是当前筛选条件下的日记数。</p>
 */
@Data
@Builder
@Schema(description = "足迹统计")
public class DiaryFootprintStatsVO {

    @Schema(description = "定位日记总数（有经纬度、未删除）", example = "42")
    private Integer locatedCount;

    @Schema(description = "记录城市数量", example = "8")
    private Integer cityCount;

    @Schema(description = "记录地点数量（按 placeKey 去重）", example = "23")
    private Integer placeCount;

    @Schema(description = "当前筛选条件下的日记数", example = "37")
    private Integer filteredCount;
}
