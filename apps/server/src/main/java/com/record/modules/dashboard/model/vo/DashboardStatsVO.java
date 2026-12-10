package com.record.modules.dashboard.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@Schema(description = "仪表盘统计数据")
public class DashboardStatsVO {

    @Schema(description = "用户总数")
    private Long userCount;

    @Schema(description = "日记总数")
    private Long diaryCount;

    @Schema(description = "打卡记录总数")
    private Long checkinCount;

    @Schema(description = "记账条目总数")
    private Long ledgerCount;

    @Schema(description = "纪念日总数")
    private Long memorialCount;

    @Schema(description = "知识库总数")
    private Long knowledgeCount;

    @Schema(description = "今日新增日记")
    private Long todayDiaryCount;

    @Schema(description = "今日打卡")
    private Long todayCheckinCount;

    @Schema(description = "今日记账")
    private Long todayLedgerCount;

    @Schema(description = "近 14 天活动（按天聚合，缺失日期补 0）")
    private List<DailyActivityVO> dailyActivity;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "单日活动量")
    public static class DailyActivityVO {
        private LocalDate date;
        private long diaryCount;
        private long checkinCount;
        private long ledgerCount;
    }
}