package com.record.modules.ai.controller;

import com.record.common.context.UserContext;
import com.record.common.model.ApiResponse;
import com.record.modules.ai.model.dto.AiProviderSaveRequest;
import com.record.modules.ai.model.dto.AiProviderTestRequest;
import com.record.modules.ai.model.vo.AiProviderTestVO;
import com.record.modules.ai.model.vo.AiProviderVO;
import com.record.modules.ai.service.AiProviderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 模型供应商绑定管理（用户级）。
 * 系统级 biz_ai_provider 本期不暴露接口，仅在列表中以 scope=SYSTEM 只读展示。
 */
@Tag(name = "AI 模型供应商")
@RestController
@RequestMapping("/ai/providers")
public class AiProviderController {

    private final AiProviderService aiProviderService;

    public AiProviderController(AiProviderService aiProviderService) {
        this.aiProviderService = aiProviderService;
    }

    @Operation(summary = "绑定列表（用户级 + 系统级）")
    @GetMapping
    public ApiResponse<List<AiProviderVO>> list() {
        return ApiResponse.success(aiProviderService.list(UserContext.getUserId()));
    }

    @Operation(summary = "新建/编辑绑定（id 为空新建；apiKey 编辑时留空沿用旧 Key）")
    @PostMapping
    public ApiResponse<AiProviderVO> save(@Valid @RequestBody AiProviderSaveRequest request) {
        return ApiResponse.success(aiProviderService.save(UserContext.getUserId(), request));
    }

    @Operation(summary = "删除绑定")
    @DeleteMapping("/{id}")
    public ApiResponse<Boolean> delete(@PathVariable Long id) {
        aiProviderService.delete(UserContext.getUserId(), id);
        return ApiResponse.success(Boolean.TRUE);
    }

    @Operation(summary = "设为默认绑定")
    @PutMapping("/{id}/default")
    public ApiResponse<Boolean> setDefault(@PathVariable Long id) {
        aiProviderService.setDefault(UserContext.getUserId(), id);
        return ApiResponse.success(Boolean.TRUE);
    }

    @Operation(summary = "连通性测试（传 providerId 测已保存配置，否则测表单草稿）")
    @PostMapping("/test")
    public ApiResponse<AiProviderTestVO> test(@RequestBody AiProviderTestRequest request) {
        return ApiResponse.success(aiProviderService.test(UserContext.getUserId(), request));
    }
}
