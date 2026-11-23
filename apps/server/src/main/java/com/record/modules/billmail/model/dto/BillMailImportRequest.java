package com.record.modules.billmail.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 导入账单邮件请求体：填解压码（zip 密码）触发解析导入。
 */
@Data
@Schema(description = "导入账单邮件请求体")
public class BillMailImportRequest {

    @Schema(description = "解压码（邮件里小米提供的 zip 密码）", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank
    @Size(max = 64)
    private String password;

    @Schema(description = "导入目标账本 ID；不传则取第一个账本，没有账本时自动创建「小米钱包」")
    private Long bookId;
}
