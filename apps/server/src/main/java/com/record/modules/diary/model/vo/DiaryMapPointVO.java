package com.record.modules.diary.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

/**
 * 足迹地图点位（GET /diaries/map-points）。
 * <p>只包含有经纬度的日记；coverImage 取该日记的第一张图片（无图则为 null）。</p>
 */
@Data
@Builder
@Schema(description = "足迹地图点位")
public class DiaryMapPointVO {

    @Schema(description = "日记 ID", example = "101")
    private Long id;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "记录日期", example = "2026-03-21")
    private LocalDate recordDate;

    @Schema(description = "纬度", example = "22.5039")
    private Double latitude;

    @Schema(description = "经度", example = "113.9506")
    private Double longitude;

    @Schema(description = "地点名称", example = "深圳湾公园")
    private String locationName;

    @Schema(description = "城市", example = "深圳市")
    private String city;

    @Schema(description = "封面图（OSS 相对路径）", example = "diary/20260321/demo.jpg")
    private String coverImage;
}
