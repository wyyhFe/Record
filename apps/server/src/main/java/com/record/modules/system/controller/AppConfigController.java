package com.record.modules.system.controller;

import com.record.common.model.ApiResponse;
import com.record.modules.system.model.dto.ConfigItemRequest;
import com.record.modules.system.model.entity.AppConfig;
import com.record.modules.system.model.vo.PublicConfigVO;
import com.record.modules.system.service.AppConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 站点配置接口：公开读取 + 后台维护。
 */
@Tag(name = "站点配置")
@RestController
public class AppConfigController {

    private final AppConfigService appConfigService;

    public AppConfigController(AppConfigService appConfigService) {
        this.appConfigService = appConfigService;
    }

    @Operation(summary = "获取公开站点配置（匿名）")
    @GetMapping("/config/public")
    public ApiResponse<PublicConfigVO> publicConfig() {
        return ApiResponse.success(appConfigService.getPublicConfig());
    }

    @Operation(summary = "获取全量配置（管理端）")
    @GetMapping("/system/config/list")
    public ApiResponse<List<AppConfig>> list() {
        return ApiResponse.success(appConfigService.listAll());
    }

    @Operation(summary = "批量保存配置（管理端）")
    @PutMapping("/system/config/batch")
    public ApiResponse<Integer> batch(@Valid @RequestBody List<ConfigItemRequest> items) {
        return ApiResponse.success(appConfigService.batchUpdate(items));
    }
}
