package com.record.modules.ai.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.record.common.exception.BusinessException;
import com.record.common.exception.ErrorCode;
import com.record.modules.ai.mapper.AiProviderMapper;
import com.record.modules.ai.mapper.AiUserProviderMapper;
import com.record.modules.ai.model.dto.AiProviderSaveRequest;
import com.record.modules.ai.model.dto.AiProviderTestRequest;
import com.record.modules.ai.model.entity.AiProviderEntity;
import com.record.modules.ai.model.entity.AiUserProviderEntity;
import com.record.modules.ai.model.vo.AiProviderTestVO;
import com.record.modules.ai.model.vo.AiProviderVO;
import com.record.modules.ai.provider.AiGateway;
import com.record.modules.ai.provider.AiModelSpec;
import com.record.modules.ai.provider.AiProviderRegistry;
import com.record.modules.ai.provider.AiProviderProtocol;
import com.record.modules.ai.provider.OpenAiCompatibleProtocol;
import com.record.modules.ai.provider.ProviderKeyCipher;
import com.record.modules.ai.provider.ResolvedAiProvider;
import com.record.modules.ai.service.AiProviderService;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 供应商绑定管理实现。写操作后统一 registry.invalidate(userId) 保证缓存一致性。
 */
@Slf4j
@Service
public class AiProviderServiceImpl implements AiProviderService {

    private static final int TEST_MAX_TOKENS = 64;
    private static final Duration TEST_TIMEOUT = Duration.ofSeconds(15);

    private final AiUserProviderMapper userProviderMapper;
    private final AiProviderMapper systemProviderMapper;
    private final AiProviderRegistry registry;
    private final AiGateway gateway;
    private final ObjectMapper objectMapper;
    private final Map<String, AiProviderProtocol> protocolMap;

    public AiProviderServiceImpl(AiUserProviderMapper userProviderMapper,
                                 AiProviderMapper systemProviderMapper,
                                 AiProviderRegistry registry,
                                 AiGateway gateway,
                                 ObjectMapper objectMapper,
                                 List<AiProviderProtocol> protocols) {
        this.userProviderMapper = userProviderMapper;
        this.systemProviderMapper = systemProviderMapper;
        this.registry = registry;
        this.gateway = gateway;
        this.objectMapper = objectMapper;
        this.protocolMap = new ConcurrentHashMap<>();
        for (AiProviderProtocol protocol : protocols) {
            protocolMap.put(protocol.protocol(), protocol);
        }
    }

    @Override
    public List<AiProviderVO> list(Long userId) {
        List<AiProviderVO> result = new ArrayList<>();
        List<AiUserProviderEntity> userRows = userProviderMapper.selectList(
                new LambdaQueryWrapper<AiUserProviderEntity>()
                        .eq(AiUserProviderEntity::getUserId, userId)
                        .orderByDesc(AiUserProviderEntity::getIsDefault)
                        .orderByAsc(AiUserProviderEntity::getId));
        for (AiUserProviderEntity row : userRows) {
            result.add(toVo(row.getId(), AiProviderRegistry.SCOPE_USER, row.getName(), row.getProtocol(),
                    row.getBaseUrl(), row.getKeyHint(), row.getApiKeyCipher(), row.getChatModel(),
                    row.getEmbeddingModel(), row.getEmbeddingDimensions(), row.getModelsJson(),
                    row.getHeadersJson(), row.getIsDefault()));
        }
        List<AiProviderEntity> systemRows = systemProviderMapper.selectList(
                new LambdaQueryWrapper<AiProviderEntity>()
                        .eq(AiProviderEntity::getEnabled, true)
                        .orderByAsc(AiProviderEntity::getId));
        for (AiProviderEntity row : systemRows) {
            result.add(toVo(row.getId(), AiProviderRegistry.SCOPE_SYSTEM, row.getName(), row.getProtocol(),
                    row.getBaseUrl(), row.getKeyHint(), row.getApiKeyCipher(), row.getChatModel(),
                    row.getEmbeddingModel(), row.getEmbeddingDimensions(), row.getModelsJson(),
                    row.getHeadersJson(), Boolean.FALSE));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AiProviderVO save(Long userId, AiProviderSaveRequest request) {
        String protocol = normalizeProtocol(request.getProtocol());
        boolean isCreate = request.getId() == null;

        AiUserProviderEntity entity;
        if (isCreate) {
            requireApiKey(request);
            entity = new AiUserProviderEntity();
            entity.setUserId(userId);
            long existing = userProviderMapper.selectCount(
                    new LambdaQueryWrapper<AiUserProviderEntity>().eq(AiUserProviderEntity::getUserId, userId));
            entity.setIsDefault(existing == 0 || Boolean.TRUE.equals(request.getIsDefault()));
        } else {
            entity = userProviderMapper.selectById(request.getId());
            if (entity == null || !userId.equals(entity.getUserId())) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "绑定不存在");
            }
            if (StringUtils.hasText(request.getApiKey())) {
                entity.setApiKeyCipher(ProviderKeyCipher.encrypt(request.getApiKey()));
                entity.setKeyHint(ProviderKeyCipher.hint(request.getApiKey()));
            }
            if (Boolean.TRUE.equals(request.getIsDefault())) {
                entity.setIsDefault(true);
            }
        }
        ensureNameUnique(userId, request.getName(), request.getId());

        entity.setName(request.getName().trim());
        entity.setProtocol(protocol);
        entity.setBaseUrl(request.getBaseUrl().trim());
        entity.setChatModel(trimToNull(request.getChatModel()));
        entity.setEmbeddingModel(trimToNull(request.getEmbeddingModel()));
        entity.setEmbeddingDimensions(request.getEmbeddingDimensions());
        entity.setModelsJson(toJson(request.getModels()));
        entity.setHeadersJson(toJson(request.getHeaders()));

        if (isCreate) {
            entity.setApiKeyCipher(ProviderKeyCipher.encrypt(request.getApiKey()));
            entity.setKeyHint(ProviderKeyCipher.hint(request.getApiKey()));
            userProviderMapper.insert(entity);
        } else {
            userProviderMapper.updateById(entity);
        }
        if (Boolean.TRUE.equals(entity.getIsDefault())) {
            clearOtherDefaults(userId, entity.getId());
        }
        registry.invalidate(userId);
        return toVo(entity.getId(), AiProviderRegistry.SCOPE_USER, entity.getName(), entity.getProtocol(),
                entity.getBaseUrl(), entity.getKeyHint(), entity.getApiKeyCipher(), entity.getChatModel(),
                entity.getEmbeddingModel(), entity.getEmbeddingDimensions(), entity.getModelsJson(),
                entity.getHeadersJson(), entity.getIsDefault());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long userId, Long id) {
        AiUserProviderEntity entity = userProviderMapper.selectById(id);
        if (entity == null || !userId.equals(entity.getUserId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "绑定不存在");
        }
        userProviderMapper.deleteById(id);
        if (Boolean.TRUE.equals(entity.getIsDefault())) {
            AiUserProviderEntity next = userProviderMapper.selectOne(
                    new LambdaQueryWrapper<AiUserProviderEntity>()
                            .eq(AiUserProviderEntity::getUserId, userId)
                            .orderByAsc(AiUserProviderEntity::getId)
                            .last("LIMIT 1"));
            if (next != null) {
                next.setIsDefault(true);
                userProviderMapper.updateById(next);
            }
        }
        registry.invalidate(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setDefault(Long userId, Long id) {
        AiUserProviderEntity entity = userProviderMapper.selectById(id);
        if (entity == null || !userId.equals(entity.getUserId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "绑定不存在");
        }
        clearOtherDefaults(userId, id);
        entity.setIsDefault(true);
        userProviderMapper.updateById(entity);
        registry.invalidate(userId);
    }

    @Override
    public AiProviderTestVO test(Long userId, AiProviderTestRequest request) {
        long start = System.currentTimeMillis();
        ResolvedAiProvider provider;
        String model;
        if (request.getProviderId() != null) {
            provider = registry.resolveChatProvider(userId, request.getProviderId());
            model = provider.effectiveChatModel(request.getModel());
            if (!StringUtils.hasText(model)) {
                return fail(start, null, "该绑定未配置默认聊天模型，请在表单中填写 model");
            }
        } else {
            if (!StringUtils.hasText(request.getBaseUrl()) || !StringUtils.hasText(request.getApiKey())
                    || !StringUtils.hasText(orDefault(request.getChatModel(), request.getModel()))) {
                return fail(start, null, "草稿测试需要 baseUrl、apiKey、chatModel 三个参数");
            }
            provider = draftProvider(request);
            model = provider.effectiveChatModel(request.getModel());
        }

        try {
            AiProviderProtocol protocolImpl = protocolMap.get(provider.protocol());
            if (protocolImpl == null) {
                return fail(start, model, "不支持的协议：" + provider.protocol());
            }
            dev.langchain4j.model.chat.ChatModel chatModel = gateway.buildChatModel(
                    provider, model, 0.2, TEST_MAX_TOKENS, TEST_TIMEOUT);
            dev.langchain4j.model.chat.response.ChatResponse chatResponse = chatModel.chat(List.of(
                    SystemMessage.from("你是连通性测试助手，收到任何消息都只回复：OK"),
                    UserMessage.from("ping")));
            String reply = chatResponse != null && chatResponse.aiMessage() != null
                    ? chatResponse.aiMessage().text() : null;
            long latency = System.currentTimeMillis() - start;
            log.info("[ai-provider-test] 用户 {} 测试供应商 {} 模型 {} 成功，耗时 {}ms",
                    userId, provider.name(), model, latency);
            return AiProviderTestVO.builder()
                    .ok(true).latencyMs(latency).model(model)
                    .reply(reply == null ? "" : reply.trim())
                    .build();
        } catch (Exception ex) {
            String message = ex.getMessage();
            log.info("[ai-provider-test] 用户 {} 测试供应商 {} 模型 {} 失败：{}",
                    userId, provider.name(), model, message);
            return fail(start, model, message == null ? ex.getClass().getSimpleName() : message);
        }
    }

    // ———————————————————— 内部 ————————————————————

    private ResolvedAiProvider draftProvider(AiProviderTestRequest request) {
        String chatModel = StringUtils.hasText(request.getChatModel()) ? request.getChatModel() : request.getModel();
        return new ResolvedAiProvider(0L, "DRAFT", "draft",
                normalizeProtocol(request.getProtocol()), request.getBaseUrl().trim(), request.getApiKey(),
                chatModel, null, null, List.of(), Map.of(), null, String.valueOf(System.nanoTime()));
    }

    private AiProviderTestVO fail(long start, String model, String error) {
        return AiProviderTestVO.builder()
                .ok(false)
                .latencyMs(System.currentTimeMillis() - start)
                .model(model)
                .error(shortMessage(error))
                .build();
    }

    private String shortMessage(String message) {
        if (message == null) {
            return "未知错误";
        }
        return message.length() > 500 ? message.substring(0, 500) : message;
    }

    private void requireApiKey(AiProviderSaveRequest request) {
        if (!StringUtils.hasText(request.getApiKey())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "API Key 不能为空");
        }
    }

    private void ensureNameUnique(Long userId, String name, Long excludeId) {
        Long count = userProviderMapper.selectCount(
                new LambdaQueryWrapper<AiUserProviderEntity>()
                        .eq(AiUserProviderEntity::getUserId, userId)
                        .eq(AiUserProviderEntity::getName, name.trim())
                        .ne(excludeId != null, AiUserProviderEntity::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "已存在同名绑定：" + name);
        }
    }

    private void clearOtherDefaults(Long userId, Long keepId) {
        List<AiUserProviderEntity> defaults = userProviderMapper.selectList(
                new LambdaQueryWrapper<AiUserProviderEntity>()
                        .eq(AiUserProviderEntity::getUserId, userId)
                        .eq(AiUserProviderEntity::getIsDefault, true));
        for (AiUserProviderEntity row : defaults) {
            if (!keepId.equals(row.getId())) {
                row.setIsDefault(false);
                userProviderMapper.updateById(row);
            }
        }
    }

    private String normalizeProtocol(String protocol) {
        String value = StringUtils.hasText(protocol) ? protocol.trim() : OpenAiCompatibleProtocol.PROTOCOL;
        if (!protocolMap.containsKey(value)) {
            throw new BusinessException(ErrorCode.BAD_REQUEST,
                    "不支持的协议：" + value + "（当前支持 " + protocolMap.keySet() + "）");
        }
        return value;
    }

    private String toJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "配置序列化失败：" + ex.getMessage());
        }
    }

    private AiProviderVO toVo(Long id, String scope, String name, String protocol, String baseUrl,
                              String keyHint, String apiKeyCipher, String chatModel, String embeddingModel,
                              Integer embeddingDimensions, String modelsJson, String headersJson,
                              Boolean isDefault) {
        List<AiModelSpec> models = parseModels(modelsJson);
        Map<String, String> headers = parseHeaders(headersJson);
        return AiProviderVO.builder()
                .id(id)
                .scope(scope)
                .name(name)
                .protocol(StringUtils.hasText(protocol) ? protocol : OpenAiCompatibleProtocol.PROTOCOL)
                .baseUrl(baseUrl)
                .keyHint(keyHint)
                .hasKey(StringUtils.hasText(apiKeyCipher))
                .chatModel(chatModel)
                .embeddingModel(embeddingModel)
                .embeddingDimensions(embeddingDimensions)
                .models(models)
                .headers(headers)
                .isDefault(isDefault)
                .build();
    }

    private List<AiModelSpec> parseModels(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json,
                    objectMapper.getTypeFactory().constructCollectionType(List.class, AiModelSpec.class));
        } catch (Exception ex) {
            return List.of();
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> parseHeaders(String json) {
        if (!StringUtils.hasText(json)) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String orDefault(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }
}
