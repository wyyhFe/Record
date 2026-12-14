package com.record.modules.checkin.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.enums.CheckinMediaType;
import com.record.common.model.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 打卡附件实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_checkin_media")
@Schema(description = "打卡附件实体")
public class CheckinMedia extends BaseEntity {

    @TableId
    @Schema(description = "主键 ID", example = "1")
    private Long id;

    @Schema(description = "打卡记录 ID", example = "101")
    private Long recordId;

    @Schema(description = "附件类型", example = "1")
    private CheckinMediaType mediaType;

    @Schema(description = "OSS 相对路径", example = "checkin/20260615/demo.jpg")
    private String filePath;

    @Schema(description = "排序值", example = "1")
    private Integer sortOrder;
}
