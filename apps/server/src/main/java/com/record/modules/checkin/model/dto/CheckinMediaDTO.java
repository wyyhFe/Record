package com.record.modules.checkin.model.dto;

import com.record.common.enums.CheckinMediaType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 打卡附件结构。
 */
@Data
@Schema(description = "打卡附件结构")
public class CheckinMediaDTO {

    @Schema(description = "附件类型", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    @NotNull
    private CheckinMediaType mediaType;

    @Schema(description = "OSS 相对路径", requiredMode = Schema.RequiredMode.REQUIRED, example = "checkin/20260615/demo.jpg")
    @NotBlank
    private String filePath;

    @Schema(description = "排序值", example = "1")
    private Integer sortOrder;
}
