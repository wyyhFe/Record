package com.record.modules.system.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 站点配置项（key-value + 后台展示元信息）。
 * 只承载非翻译类的动态配置（备案号、开关等）。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_app_config")
public class AppConfig extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 唯一键，如 footer.icp。 */
    private String configKey;

    /** 配置值（标量字符串）。 */
    private String configValue;

    /** text / switch / date。 */
    private String valueType;

    /** footer / login。 */
    private String groupKey;

    /** 后台表单里的字段名。 */
    private String label;

    /** 字段说明。 */
    private String hint;

    /** 是否允许匿名读取（公开接口只返回 1）。 */
    private Boolean isPublic;

    private Integer sortOrder;
}
