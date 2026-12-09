package com.record.modules.weather.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 当前天气返回对象（写日记自动填充用）。
 */
@Data
@Builder
@Schema(description = "当前天气返回对象")
public class WeatherVO {

    @Schema(description = "天气现象（腾讯原文，如 晴/多云/小雨）", example = "晴")
    private String text;

    @Schema(description = "温度，单位 ℃", example = "26")
    private Integer temperature;

    @Schema(description = "湿度，单位 %", example = "45")
    private Integer humidity;

    @Schema(description = "风向风力（腾讯原文）", example = "东风 <3级")
    private String wind;

    @Schema(description = "行政区划代码", example = "440300")
    private String adcode;
}
