package com.record.modules.ai.model.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 连通性测试结果。
 */
@Data
@Builder
@Schema(description = "模型供应商连通性测试结果")
public class AiProviderTestVO {

    @Schema(description = "是否连通成功")
    private boolean ok;

    @Schema(description = "耗时（毫秒）")
    private long latencyMs;

    @Schema(description = "实际使用的模型")
    private String model;

    @Schema(description = "模型回复（成功时）")
    private String reply;

    @Schema(description = "失败原因（失败时）")
    private String error;
}
