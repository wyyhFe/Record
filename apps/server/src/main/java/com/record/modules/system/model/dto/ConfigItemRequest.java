package com.record.modules.system.model.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 站点配置批量保存的单项。
 */
@Data
public class ConfigItemRequest {

    @NotBlank(message = "配置键不能为空")
    private String key;

    /** 标量字符串；i18n 类型为 JSON 字符串。 */
    private String value;
}
