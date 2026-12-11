package com.record.modules.diary.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 足迹地图数据（GET /diaries/footprint）。
 * <p>统计与分面按账号全量算，points 按筛选条件算，前端直接消费同一份结果，
 * 保证「地图标记、列表、统计」三处数字一致。</p>
 */
@Data
@Builder
@Schema(description = "足迹地图数据")
public class DiaryFootprintVO {

    @Schema(description = "统计口径")
    private DiaryFootprintStatsVO stats;

    @Schema(description = "省级筛选选项（全量口径）")
    private List<String> provinces;

    @Schema(description = "市级筛选选项（全量口径）")
    private List<DiaryFootprintCityVO> cities;

    @Schema(description = "是否因为上限截断了点位（前端需要提示）")
    private Boolean truncated;

    @Schema(description = "筛选后的点位（按记录日期倒序）")
    private List<DiaryFootprintPointVO> points;
}
