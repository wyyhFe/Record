package com.record.modules.billmail.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 导入结果 VO。
 */
@Data
@Builder
@Schema(description = "账单导入结果 VO")
public class BillMailImportResultVO {

    @Schema(description = "记录 ID")
    private Long recordId;

    @Schema(description = "导入后记录状态：IMPORTED / FAILED")
    private String status;

    @Schema(description = "成功导入条数")
    private int importedCount;

    @Schema(description = "跳过行数（空行/无法解析行）")
    private int skippedRows;

    @Schema(description = "逐行失败明细（≤20 条）")
    private List<String> failedRows;

    @Schema(description = "导入目标账本 ID")
    private Long bookId;

    @Schema(description = "导入目标账本名")
    private String bookName;
}
