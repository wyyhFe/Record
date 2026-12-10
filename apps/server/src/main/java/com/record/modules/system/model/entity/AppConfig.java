package com.record.modules.system.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 站点配置项（key-value + 后台展示元信息）。
 *
 * <p>由 {@code AppConfigBootstrap} 在启动期建表并按 key 幂等补种，
 * {@code configValue} 为标量字符串；类型为 {@code i18n} 时存
 * {@code {"zh-CN":"…","en":"…"}}，由前端按当前语言取值。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_app_config")
public class AppConfig extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 唯一键，如 footer.copyright。 */
    private String configKey;

    /** 配置值（标量或 i18n JSON）。 */
    private String configValue;

    /** text / textarea / i18n / switch。 */
    private String valueType;

    /** site / footer / explore / login。 */
    private String groupKey;

    /** 后台表单里的字段名。 */
    private String label;

    /** 字段说明。 */
    private String hint;

    /** 是否允许匿名读取（公开接口只返回 1）。 */
    private Boolean isPublic;

    private Integer sortOrder;
}
