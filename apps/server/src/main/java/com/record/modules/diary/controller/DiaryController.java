package com.record.modules.diary.controller;

import com.record.common.context.UserContext;
import com.record.common.enums.VisibilityType;
import com.record.common.model.ApiResponse;
import com.record.common.model.PageResult;
import com.record.common.util.PageQuery;
import com.record.modules.diary.model.dto.CreateDiaryRequest;
import com.record.modules.diary.model.dto.UpdateDiaryRequest;
import com.record.modules.diary.model.vo.DiaryFootprintDetailVO;
import com.record.modules.diary.model.vo.DiaryFootprintVO;
import com.record.modules.diary.model.vo.DiaryMapPointVO;
import com.record.modules.diary.model.vo.DiaryVO;
import com.record.modules.diary.service.DiaryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 日记基础接口。
 */
@Tag(name = "日记管理")
@RestController
@RequestMapping("/diaries")
public class DiaryController {

    private final DiaryService diaryService;

    public DiaryController(DiaryService diaryService) {
        this.diaryService = diaryService;
    }

    @Operation(summary = "创建日记")
    @PostMapping("/create")
    public ApiResponse<DiaryVO> create(@Valid @RequestBody CreateDiaryRequest request) {
        return ApiResponse.success(diaryService.create(UserContext.getUserId(), request));
    }

    @Operation(summary = "更新日记")
    @PutMapping("/update/{id}")
    public ApiResponse<DiaryVO> update(@PathVariable Long id, @Valid @RequestBody UpdateDiaryRequest request) {
        return ApiResponse.success(diaryService.update(UserContext.getUserId(), id, request));
    }

    @Operation(summary = "分页查询日记")
    @GetMapping("/list")
    public ApiResponse<PageResult<DiaryVO>> list(PageQuery pageQuery,
                                            VisibilityType visibility,
                                            Long tagId,
                                            String keyword) {
        return ApiResponse.success(PageResult.from(diaryService.list(UserContext.getUserId(), pageQuery, visibility, tagId, keyword)));
    }

    @Operation(summary = "查询日记详情")
    @GetMapping("/detail/{id}")
    public ApiResponse<DiaryVO> detail(@PathVariable Long id) {
        return ApiResponse.success(diaryService.detail(UserContext.getUserId(), id));
    }

    /**
     * 足迹地图点位：当前账号、未删除、经纬度非空的日记（上限 500 条，按记录日期倒序）。
     */
    @Operation(summary = "足迹地图点位")
    @GetMapping("/map-points")
    public ApiResponse<List<DiaryMapPointVO>> mapPoints(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return ApiResponse.success(diaryService.mapPoints(UserContext.getUserId(), startDate, endDate));
    }

    /**
     * 足迹地图数据：统计 + 筛选分面 + 点位。地图标记与右侧列表消费同一份结果，避免两处数字不一致。
     */
    @Operation(summary = "足迹地图数据")
    @GetMapping("/footprint")
    public ApiResponse<DiaryFootprintVO> footprint(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String province,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String contentType) {
        return ApiResponse.success(diaryService.footprint(
                UserContext.getUserId(), startDate, endDate, province, city, contentType));
    }

    /**
     * 足迹相册按需数据：正文摘要 + 全部图片。只在打开相册弹窗时调用，避免地图 payload 过大。
     */
    @Operation(summary = "足迹相册详情")
    @GetMapping("/footprint/details")
    public ApiResponse<List<DiaryFootprintDetailVO>> footprintDetails(@RequestParam List<Long> ids) {
        return ApiResponse.success(diaryService.footprintDetails(UserContext.getUserId(), ids));
    }

    @Operation(summary = "删除日记")
    @DeleteMapping("/delete/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        diaryService.delete(UserContext.getUserId(), id);
        return ApiResponse.success();
    }

    @Operation(summary = "恢复日记")
    @PostMapping("/restore/{id}")
    public ApiResponse<Void> restore(@PathVariable Long id) {
        diaryService.restore(UserContext.getUserId(), id);
        return ApiResponse.success();
    }

    @Operation(summary = "强制删除日记")
    @DeleteMapping("/force-delete/{id}")
    public ApiResponse<Void> forceDelete(@PathVariable Long id) {
        diaryService.forceDelete(UserContext.getUserId(), id);
        return ApiResponse.success();
    }

    @Operation(summary = "搜索日记")
    @GetMapping("/search")
    public ApiResponse<PageResult<DiaryVO>> search(String keyword, PageQuery pageQuery) {
        return ApiResponse.success(PageResult.from(diaryService.list(UserContext.getUserId(), pageQuery, null, null, keyword)));
    }

    @Operation(summary = "日记大厅 - 分页查询所有公开日记")
    @GetMapping("/hall")
    public ApiResponse<PageResult<DiaryVO>> hall(PageQuery pageQuery) {
        return ApiResponse.success(PageResult.from(diaryService.hall(pageQuery)));
    }

    @Operation(summary = "查询指定用户的公开日记列表")
    @GetMapping("/public/{userId}")
    public ApiResponse<PageResult<DiaryVO>> publicListByUser(@PathVariable Long userId, PageQuery pageQuery) {
        return ApiResponse.success(PageResult.from(diaryService.publicListByUser(userId, pageQuery)));
    }

    @Operation(summary = "查看公开日记详情")
    @GetMapping("/public-detail/{id}")
    public ApiResponse<DiaryVO> publicDetail(@PathVariable Long id) {
        return ApiResponse.success(diaryService.publicDetail(id));
    }
}
