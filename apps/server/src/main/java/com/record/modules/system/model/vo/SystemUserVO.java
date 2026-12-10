package com.record.modules.system.model.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.record.common.enums.CommonStatus;
import com.record.common.enums.GenderType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 后台用户列表项：只暴露展示需要的字段，绝不带 passwordHash。
 */
@Data
@Builder
@Schema(description = "后台用户列表项")
public class SystemUserVO {

    @Schema(description = "账号 ID（字符串防精度丢失）")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String nickname;

    private String avatarPath;

    private GenderType gender;

    private LocalDate birthday;

    private String signature;

    private CommonStatus status;

    private String timezone;

    private LocalDateTime createdAt;

    @Schema(description = "被合并到的目标账号 ID（未合并为 null）")
    @JsonSerialize(using = ToStringSerializer.class)
    private Long mergedIntoAccountId;

    @Schema(description = "角色名列表")
    private List<String> roles;
}