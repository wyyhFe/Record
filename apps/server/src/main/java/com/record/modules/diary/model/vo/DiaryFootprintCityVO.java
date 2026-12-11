package com.record.modules.diary.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 足迹城市分面（筛选下拉的选项）。
 */
@Data
@Builder
@Schema(description = "足迹城市分面")
public class DiaryFootprintCityVO {

    @Schema(description = "城市名称", example = "深圳市")
    private String name;

    @Schema(description = "所属省份", example = "广东省")
    private String province;

    @Schema(description = "该城市的定位日记数", example = "21")
    private Integer count;
}
