package com.record.modules.diary.model.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 足迹相册弹窗用的按需数据（GET /diaries/footprint/details）。
 * <p>正文与全量图片体积大，不放进足迹点位里随地图一起下发，只在打开弹窗时按 id 拉取。</p>
 */
@Data
@Builder
@Schema(description = "足迹相册详情")
public class DiaryFootprintDetailVO {

    @JsonSerialize(using = ToStringSerializer.class)
    @Schema(description = "日记 ID", example = "101")
    private Long id;

    @Schema(description = "正文摘要（纯文本截断，最多 200 字）", example = "今天去了海边……")
    private String excerpt;

    @Schema(description = "该日记的全部图片（OSS 相对路径，按 sortOrder 升序）")
    private List<String> images;
}
