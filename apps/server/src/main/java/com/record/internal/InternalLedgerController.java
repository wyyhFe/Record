package com.record.internal;

import com.record.common.model.ApiResponse;
import com.record.modules.ledger.model.vo.LedgerBookVO;
import com.record.modules.ledger.model.vo.LedgerEntryVO;
import com.record.modules.ledger.service.LedgerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 服务间内部只读接口（供 Python agent 等可信服务调用，非浏览器端点）。
 *
 * <p>路径以 /internal/** 暴露：SecurityConfig 放行 JWT（PERMIT_ALL），由
 * {@link InternalTokenInterceptor} 校验 X-Internal-Token 头（与 app.internal-token 同源）。
 * 只读、不返回任何敏感凭据；未来导入 agent 回写账单仍需走业务写入方（Java），不在此处。</p>
 */
@Tag(name = "Internal", description = "服务间内部只读接口")
@RestController
@RequestMapping("/internal/ledger")
@RequiredArgsConstructor
public class InternalLedgerController {

    private final LedgerService ledgerService;

    @Operation(summary = "区间账单明细（按 entryDate desc, id desc）")
    @GetMapping("/range-entries")
    public ApiResponse<List<LedgerEntryVO>> rangeEntries(
            @RequestParam @NotNull Long userId,
            @RequestParam(required = false) Long bookId,
            @RequestParam @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Integer limit) {
        return ApiResponse.success(ledgerService.rangeEntries(userId, bookId, startDate, endDate, limit));
    }

    @Operation(summary = "账本基础信息")
    @GetMapping("/book")
    public ApiResponse<LedgerBookVO> book(
            @RequestParam @NotNull Long userId,
            @RequestParam @NotNull Long bookId) {
        return ApiResponse.success(ledgerService.findBook(userId, bookId));
    }
}
