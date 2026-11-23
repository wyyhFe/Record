package com.record.modules.ai.model.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.record.common.model.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 系统级模型供应商（管理员维护、全局共享）。
 * 本期不暴露管理接口，仅作为用户未绑定时的共享兜底预留。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_ai_provider")
public class AiProviderEntity extends BaseEntity {

    @TableId
    private Long id;

    /** 展示名，唯一 */
    private String name;

    /** 协议：openai-compatible（预留 anthropic / ollama） */
    private String protocol;

    /** 网关地址（完整 base url，含路径前缀） */
    private String baseUrl;

    /** AES-256-GCM 密文（ProviderKeyCipher），主密钥走环境变量 APP_AI_PROVIDER_KEK */
    private String apiKeyCipher;

    /** 明文尾 4 位展示 hint，可为空 */
    private String keyHint;

    /** 默认聊天模型（用户请求未显式指定 model 时使用） */
    private String chatModel;

    /** 默认向量模型；null 表示该供应商不支持 RAG */
    private String embeddingModel;

    /** 向量维度；null 时用模型自身默认 */
    private Integer embeddingDimensions;

    /** AiModelSpec 数组的 JSON 串 */
    private String modelsJson;

    /** 自定义请求头 JSON 串：{"X-Title":"..."} */
    private String headersJson;

    /** 启用开关 */
    private Boolean enabled;
}
