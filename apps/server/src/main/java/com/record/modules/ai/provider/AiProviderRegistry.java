package com.record.modules.ai.provider;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.record.common.exception.BusinessException;
import com.record.common.exception.ErrorCode;
import com.record.modules.ai.mapper.AiProviderMapper;
import com.record.modules.ai.mapper.AiUserProviderMapper;
import com.record.modules.ai.model.entity.AiProviderEntity;
import com.record.modules.ai.model.entity.AiUserProviderEntity;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 供应商注册中心：DB 为唯一事实源，内存缓存 + TTL + 主动失效。
 *
 * 解析规则（对话）：
 *   请求显式 providerId → 用户绑定里找（找不到再找系统级）→ 无则 404；
 *   未指定 → 用户默认绑定 → 用户任意绑定 → 系统级第一个 → 无则提示先绑定。
 * 解析规则（向量，RAG 硬前置）：
 *   显式 providerId → 必须声明 embeddingModel；
 *   未指定 → 用户声明了 embedding 的默认绑定 → 系统级 → 无则提示绑定。
 */
@Slf4j
@Component
public class AiProviderRegistry {

    public static final String SCOPE_USER = "USER";
    public static final String SCOPE_SYSTEM = "SYSTEM";

    private static final Duration CACHE_TTL = Duration.ofSeconds(30);

    private final AiUserProviderMapper userProviderMapper;
    private final AiProviderMapper systemProviderMapper;
    private final ObjectMapper objectMapper;

    private final AtomicReference<List<ResolvedAiProvider>> systemCache = new AtomicReference<>(List.of());
    private final AtomicReference<Instant> systemLoadedAt = new AtomicReference<>(Instant.EPOCH);
    private final ConcurrentHashMap<Long, UserCacheEntry> userCache = new ConcurrentHashMap<>();

    private record UserCacheEntry(List<ResolvedAiProvider> providers, Instant loadedAt) {
    }

    public AiProviderRegistry(AiUserProviderMapper userProviderMapper,
                              AiProviderMapper systemProviderMapper,
                              ObjectMapper objectMapper) {
        this.userProviderMapper = userProviderMapper;
        this.systemProviderMapper = systemProviderMapper;
        this.objectMapper = objectMapper;
    }

    // ———————————————————— 解析 ————————————————————

    /** 解析一个可用于「对话/润写/账单分析」的供应商。 */
    public ResolvedAiProvider resolveChatProvider(Long userId, Long requestedProviderId) {
        List<ResolvedAiProvider> userRows = userProviders(userId);
        List<ResolvedAiProvider> systemRows = systemProviders();

        if (requestedProviderId != null) {
            ResolvedAiProvider hit = findById(userRows, requestedProviderId);
            if (hit == null) {
                hit = findById(systemRows, requestedProviderId);
            }
            if (hit == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "模型供应商不存在或不可用");
            }
            return hit;
        }

        ResolvedAiProvider hit = first(userRows, p -> SCOPE_USER.equals(p.scope()));
        if (hit != null) {
            return hit;
        }
        hit = first(systemRows, p -> true);
        if (hit != null) {
            return hit;
        }
        throw new BusinessException(ErrorCode.AI_PROVIDER_NOT_BOUND,
                "请先在「模型设置」中绑定模型供应商后再使用 AI 功能");
    }

    /** 解析一个可用于「向量检索/RAG」的供应商：必须声明 embeddingModel。 */
    public ResolvedAiProvider resolveEmbeddingProvider(Long userId, Long requestedProviderId) {
        List<ResolvedAiProvider> userRows = userProviders(userId);
        List<ResolvedAiProvider> systemRows = systemProviders();

        if (requestedProviderId != null) {
            ResolvedAiProvider hit = findById(userRows, requestedProviderId);
            if (hit == null) {
                hit = findById(systemRows, requestedProviderId);
            }
            if (hit == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "模型供应商不存在或不可用");
            }
            if (!hit.hasEmbedding()) {
                throw new BusinessException(ErrorCode.AI_ERROR,
                        "供应商「" + hit.name() + "」未配置向量（embedding）模型，无法用于知识库");
            }
            return hit;
        }

        ResolvedAiProvider hit = first(userRows, ResolvedAiProvider::hasEmbedding);
        if (hit != null) {
            return hit;
        }
        hit = first(systemRows, ResolvedAiProvider::hasEmbedding);
        if (hit != null) {
            return hit;
        }
        throw new BusinessException(ErrorCode.AI_PROVIDER_NOT_BOUND,
                "请先绑定支持向量（embedding）模型的供应商后再使用知识库功能");
    }

    // ———————————————————— 缓存读取 ————————————————————

    public List<ResolvedAiProvider> userProviders(Long userId) {
        Instant now = Instant.now();
        UserCacheEntry entry = userCache.compute(userId, (id, existing) -> {
            if (existing != null && Duration.between(existing.loadedAt, now).compareTo(CACHE_TTL) < 0) {
                return existing;
            }
            return new UserCacheEntry(loadUserRows(id), now);
        });
        return entry.providers();
    }

    public List<ResolvedAiProvider> systemProviders() {
        Instant now = Instant.now();
        if (Duration.between(systemLoadedAt.get(), now).compareTo(CACHE_TTL) >= 0) {
            systemCache.set(loadSystemRows());
            systemLoadedAt.set(now);
        }
        return systemCache.get();
    }

    public void invalidate(Long userId) {
        userCache.remove(userId);
    }

    public void invalidateAll() {
        userCache.clear();
        systemCache.set(List.of());
        systemLoadedAt.set(Instant.EPOCH);
    }

    // ———————————————————— 行 → ResolvedAiProvider ————————————————————

    private List<ResolvedAiProvider> loadUserRows(Long userId) {
        List<AiUserProviderEntity> rows = userProviderMapper.selectList(
                new LambdaQueryWrapper<AiUserProviderEntity>()
                        .eq(AiUserProviderEntity::getUserId, userId)
                        .orderByDesc(AiUserProviderEntity::getIsDefault)
                        .orderByAsc(AiUserProviderEntity::getId));
        List<ResolvedAiProvider> result = new ArrayList<>(rows.size());
        for (AiUserProviderEntity row : rows) {
            result.add(toResolved(row.getId(), SCOPE_USER, row.getName(), row.getProtocol(), row.getBaseUrl(),
                    row.getApiKeyCipher(), row.getKeyHint(), row.getChatModel(), row.getEmbeddingModel(),
                    row.getEmbeddingDimensions(), row.getModelsJson(), row.getHeadersJson(), row.getIsDefault()));
        }
        return List.copyOf(result);
    }

    private List<ResolvedAiProvider> loadSystemRows() {
        List<AiProviderEntity> rows = systemProviderMapper.selectList(
                new LambdaQueryWrapper<AiProviderEntity>()
                        .eq(AiProviderEntity::getEnabled, true)
                        .orderByAsc(AiProviderEntity::getId));
        List<ResolvedAiProvider> result = new ArrayList<>(rows.size());
        for (AiProviderEntity row : rows) {
            result.add(toResolved(row.getId(), SCOPE_SYSTEM, row.getName(), row.getProtocol(), row.getBaseUrl(),
                    row.getApiKeyCipher(), row.getKeyHint(), row.getChatModel(), row.getEmbeddingModel(),
                    row.getEmbeddingDimensions(), row.getModelsJson(), row.getHeadersJson(), Boolean.FALSE));
        }
        return List.copyOf(result);
    }

    private ResolvedAiProvider toResolved(Long id, String scope, String name, String protocol, String baseUrl,
                                          String apiKeyCipher, String keyHint, String chatModel,
                                          String embeddingModel, Integer embeddingDimensions,
                                          String modelsJson, String headersJson, Boolean isDefault) {
        String apiKey = null;
        if (StringUtils.hasText(apiKeyCipher)) {
            try {
                apiKey = ProviderKeyCipher.decrypt(apiKeyCipher);
            } catch (Exception ex) {
                log.error("供应商[{}] API Key 解密失败，调用该供应商将失败：{}", name, ex.getMessage());
            }
        }
        List<AiModelSpec> models = parseJson(modelsJson, new TypeReference<List<AiModelSpec>>() {
        }, List.of());
        Map<String, String> headers = parseJson(headersJson, new TypeReference<Map<String, String>>() {
        }, Map.of());
        return new ResolvedAiProvider(id, scope, name,
                StringUtils.hasText(protocol) ? protocol : OpenAiCompatibleProtocol.PROTOCOL,
                baseUrl, apiKey, chatModel, embeddingModel, embeddingDimensions, models, headers, isDefault,
                fingerprint(protocol, baseUrl, apiKey, headersJson, modelsJson, keyHint));
    }

    private <T> T parseJson(String json, TypeReference<T> type, T fallback) {
        if (!StringUtils.hasText(json)) {
            return fallback;
        }
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception ex) {
            log.warn("供应商配置 JSON 解析失败，忽略该段配置：{}", ex.getMessage());
            return fallback;
        }
    }

    private String fingerprint(String protocol, String baseUrl, String apiKey, String headersJson,
                               String modelsJson, String keyHint) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String payload = (protocol == null ? "" : protocol) + "|"
                    + (baseUrl == null ? "" : baseUrl) + "|"
                    + (apiKey == null ? "" : apiKey) + "|"
                    + (headersJson == null ? "" : headersJson) + "|"
                    + (modelsJson == null ? "" : modelsJson) + "|"
                    + (keyHint == null ? "" : keyHint);
            return HexFormat.of().formatHex(digest.digest(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            return String.valueOf(System.nanoTime());
        }
    }

    private ResolvedAiProvider findById(List<ResolvedAiProvider> rows, Long id) {
        for (ResolvedAiProvider row : rows) {
            if (id.equals(row.id())) {
                return row;
            }
        }
        return null;
    }

    private ResolvedAiProvider first(List<ResolvedAiProvider> rows, java.util.function.Predicate<ResolvedAiProvider> filter) {
        for (ResolvedAiProvider row : rows) {
            if (filter.test(row)) {
                return row;
            }
        }
        return null;
    }
}
