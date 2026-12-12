package com.record.internal;

import com.record.common.model.ApiResponse;
import com.record.internal.model.InternalCheckinStatVO;
import com.record.internal.model.InternalDiarySummaryVO;
import com.record.internal.model.InternalMemorialUpcomingVO;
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
 * 服务间内部只读接口：生活周报/月报的数据源（供 Python agent 调用）。
 *
 * <p>与 {@link InternalTokenInterceptor} 同一套安全模型：/internal/** 由
 * {@link InternalTokenInterceptor} 用 X-Internal-Token 守护，绕过用户 JWT。</p>
 */
@Tag(name = "Internal", description = "服务间内部只读接口")
@RestController
@RequestMapping("/internal/report")
@RequiredArgsConstructor
public class InternalReportController {

    /** 单次最多返回的日记摘要条数（周报/月报足够，防上下文膨胀）。 */
    private static final int MAX_DIARY_LIMIT = 300;
    private static final int DEFAULT_DIARY_LIMIT = 100;

    private final InternalReportService internalReportService;

    @Operation(summary = "区间日记摘要")
    @GetMapping("/diaries")
    public ApiResponse<List<InternalDiarySummaryVO>> diaries(
            @RequestParam @NotNull Long userId,
            @RequestParam @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Integer limit) {
        int size = limit == null ? DEFAULT_DIARY_LIMIT : Math.min(Math.max(limit, 1), MAX_DIARY_LIMIT);
        return ApiResponse.success(internalReportService.diaries(userId, startDate, endDate, size));
    }

    @Operation(summary = "打卡任务区间统计")
    @GetMapping("/checkins")
    public ApiResponse<List<InternalCheckinStatVO>> checkins(
            @RequestParam @NotNull Long userId,
            @RequestParam @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ApiResponse.success(internalReportService.checkins(userId, startDate, endDate));
    }

    @Operation(summary = "未来 N 天内的纪念日")
    @GetMapping("/memorials")
    public ApiResponse<List<InternalMemorialUpcomingVO>> memorials(
            @RequestParam @NotNull Long userId,
            @RequestParam(defaultValue = "30") int days) {
        int span = Math.min(Math.max(days, 1), 365);
        return ApiResponse.success(internalReportService.upcomingMemorials(userId, span));
    }
}
