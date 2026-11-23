package com.record.modules.billmail.controller;

import com.record.common.model.ApiResponse;
import com.record.common.model.PageResult;
import com.record.common.util.PageQuery;
import com.record.modules.billmail.model.dto.BillMailConfigRequest;
import com.record.modules.billmail.model.dto.BillMailImportRequest;
import com.record.modules.billmail.model.vo.BillMailConfigVO;
import com.record.modules.billmail.model.vo.BillMailImportResultVO;
import com.record.modules.billmail.model.vo.BillMailRecordVO;
import com.record.modules.billmail.service.BillMailService;
import com.record.common.context.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 账单邮箱：QQ 邮箱监听配置、导入记录、填码导入。
 */
@Tag(name = "账单邮箱")
@RestController
@RequestMapping("/bill-mail")
public class BillMailController {

    private final BillMailService billMailService;

    public BillMailController(BillMailService billMailService) {
        this.billMailService = billMailService;
    }

    @Operation(summary = "查询邮箱监听配置")
    @GetMapping("/config")
    public ApiResponse<BillMailConfigVO> getConfig() {
        return ApiResponse.success(billMailService.getConfig(UserContext.getUserId()));
    }

    @Operation(summary = "保存邮箱监听配置")
    @PostMapping("/config")
    public ApiResponse<BillMailConfigVO> saveConfig(@Valid @RequestBody BillMailConfigRequest request) {
        return ApiResponse.success(billMailService.saveConfig(UserContext.getUserId(), request));
    }

    @Operation(summary = "分页查询导入记录")
    @GetMapping("/records")
    public ApiResponse<PageResult<BillMailRecordVO>> listRecords(PageQuery pageQuery, String status) {
        return ApiResponse.success(billMailService.listRecords(UserContext.getUserId(), status, pageQuery));
    }

    @Operation(summary = "填解压码并导入账单")
    @PostMapping("/records/{id}/import")
    public ApiResponse<BillMailImportResultVO> importRecord(@PathVariable Long id,
                                                            @Valid @RequestBody BillMailImportRequest request) {
        return ApiResponse.success(billMailService.importRecord(UserContext.getUserId(), id, request));
    }

    @Operation(summary = "忽略一封待导入邮件")
    @PostMapping("/records/{id}/dismiss")
    public ApiResponse<Void> dismissRecord(@PathVariable Long id) {
        billMailService.dismissRecord(UserContext.getUserId(), id);
        return ApiResponse.success();
    }

    @Operation(summary = "手动检查邮箱一次")
    @PostMapping("/check-now")
    public ApiResponse<Integer> checkNow() {
        return ApiResponse.success(billMailService.checkNow(UserContext.getUserId()));
    }
}
