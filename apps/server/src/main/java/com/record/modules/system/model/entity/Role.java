package com.record.modules.system.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.record.common.enums.CommonStatus;
import com.record.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 角色实体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_role")
public class Role extends BaseEntity {

    /** 雪花 ID 以字符串下发，避免前端 Number 精度丢失。 */
    @TableId
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 角色名称（如 admin、editor）。 */
    private String name;

    /** 角色显示名（如 管理员、编辑者）。 */
    private String label;

    /** 状态。 */
    private CommonStatus status;

    /** 备注。 */
    private String remark;
}
