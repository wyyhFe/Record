package com.record.modules.diary.model.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/**
 * 足迹点位（GET /diaries/footprint）。
 * <p>只包含有经纬度的日记；placeKey 由后端按「城市 + 地点名 + 坐标网格」归一化生成，
 * 前端只按它分组，不再自行猜测两个地点是否相同。</p>
 */
@Data
@Builder
@Schema(description = "足迹点位")
public class DiaryFootprintPointVO {

    /** 雪花 ID 超出 JS 安全整数范围，序列化成字符串，避免前端丢精度 */
    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(description = "日记 ID", example = "101")
    private Long id;

    @Schema(description = "标题")
    private String title;

    @Schema(description = "记录日期", example = "2026-03-21")
    private LocalDate recordDate;

    @Schema(description = "纬度（原始值，未做坐标系转换）", example = "22.5039")
    private Double latitude;

    @Schema(description = "经度（原始值，未做坐标系转换）", example = "113.9506")
    private Double longitude;

    @Schema(description = "定位来源：1=当前定位（WGS-84）2=手动填写", example = "1")
    private Integer locationSourceType;

    @Schema(description = "地点名称", example = "深圳湾公园")
    private String locationName;

    @Schema(description = "完整地址")
    private String address;

    @Schema(description = "省份", example = "广东省")
    private String province;

    @Schema(description = "城市", example = "深圳市")
    private String city;

    @Schema(description = "区县", example = "南山区")
    private String district;

    @Schema(description = "地点归一化键（同一 placeKey 视为同一地点）")
    private String placeKey;

    @Schema(description = "封面图（OSS 相对路径）")
    private String coverImage;

    @Schema(description = "前几张图片（OSS 相对路径，最多 4 张）")
    private List<String> images;

    @Schema(description = "图片数量", example = "3")
    private Integer imageCount;

    @Schema(description = "视频数量", example = "0")
    private Integer videoCount;
}
