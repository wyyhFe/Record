package com.record.modules.ai.provider;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.common.config.AiProperties;
import com.record.modules.ai.mapper.AiUserProviderMapper;
import com.record.modules.ai.model.entity.AiUserProviderEntity;
import com.record.modules.system.mapper.RoleMapper;
import com.record.modules.system.mapper.UserRoleMapper;
import com.record.modules.system.model.entity.Role;
import com.record.modules.system.model.entity.UserRole;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 启动引导：为没有绑定任何供应商的管理员账号预置一条 DeepSeek 绑定。
 *
 * 幂等策略：
 * - 仅当 bootstrap.enabled 且配置了 deepseek.api-key 才执行；
 * - 仅覆盖「账号在 biz_ai_user_provider 下 0 条绑定」的管理员，绝不覆盖已有配置；
 * - 主密钥 APP_AI_PROVIDER_KEK 未配置时跳过并给出 warn（用户仍可在界面手动绑定）。
 */
@Slf4j
@Component
public class AiProviderBootstrap implements ApplicationRunner {

    private final AiUserProviderMapper userProviderMapper;
    private final RoleMapper roleMapper;
    private final UserRoleMapper userRoleMapper;
    private final AiProviderRegistry registry;
    private final AiProperties aiProperties;

    public AiProviderBootstrap(AiUserProviderMapper userProviderMapper,
                               RoleMapper roleMapper,
                               UserRoleMapper userRoleMapper,
                               AiProviderRegistry registry,
                               AiProperties aiProperties) {
        this.userProviderMapper = userProviderMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.registry = registry;
        this.aiProperties = aiProperties;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            bootstrapAdmins();
        } catch (Exception ex) {
            log.error("AI 供应商启动引导执行失败（不影响应用启动）：{}", ex.getMessage(), ex);
        }
    }

    private void bootstrapAdmins() {
        AiProperties.Bootstrap cfg = aiProperties.getBootstrap();
        if (!cfg.isEnabled()) {
            return;
        }
        AiProperties.Bootstrap.Deepseek deepseek = cfg.getDeepseek();
        if (!StringUtils.hasText(deepseek.getApiKey())) {
            log.info("[ai-bootstrap] 未配置 app.ai.bootstrap.deepseek.api-key，跳过管理员预置绑定");
            return;
        }
        if (!ProviderKeyCipher.kekAvailable()) {
            log.warn("[ai-bootstrap] 未配置主密钥环境变量 {}，跳过管理员预置绑定（API Key 无法加密入库）",
                    ProviderKeyCipher.KEK_ENV);
            return;
        }

        List<Role> adminRoles = roleMapper.selectList(
                new LambdaQueryWrapper<Role>().eq(Role::getName, "admin"));
        if (adminRoles.isEmpty()) {
            log.info("[ai-bootstrap] 未找到 admin 角色，跳过管理员预置绑定");
            return;
        }
        List<Long> roleIds = adminRoles.stream().map(Role::getId).toList();
        List<UserRole> userRoles = userRoleMapper.selectList(
                new LambdaQueryWrapper<UserRole>().in(UserRole::getRoleId, roleIds));
        if (userRoles.isEmpty()) {
            log.info("[ai-bootstrap] admin 角色下没有账号，跳过管理员预置绑定");
            return;
        }

        int created = 0;
        for (UserRole ur : userRoles) {
            Long accountId = ur.getAccountId();
            try {
                Long count = userProviderMapper.selectCount(
                        new LambdaQueryWrapper<AiUserProviderEntity>().eq(AiUserProviderEntity::getUserId, accountId));
                if (count != null && count > 0) {
                    continue;
                }
                AiUserProviderEntity entity = new AiUserProviderEntity();
                entity.setUserId(accountId);
                entity.setName("DeepSeek");
                entity.setProtocol(OpenAiCompatibleProtocol.PROTOCOL);
                entity.setBaseUrl(deepseek.getBaseUrl());
                entity.setApiKeyCipher(ProviderKeyCipher.encrypt(deepseek.getApiKey()));
                entity.setKeyHint(ProviderKeyCipher.hint(deepseek.getApiKey()));
                entity.setChatModel(deepseek.getChatModel());
                entity.setIsDefault(true);
                userProviderMapper.insert(entity);
                created++;
                log.info("[ai-bootstrap] 已为管理员账号 {} 预置 DeepSeek 供应商绑定（仅聊天/润写/账单分析，RAG 需另行绑定带 embedding 的供应商）",
                        accountId);
            } catch (Exception ex) {
                log.error("[ai-bootstrap] 账号 {} 预置绑定失败（跳过继续）：{}", accountId, ex.getMessage(), ex);
            }
        }
        if (created > 0) {
            registry.invalidateAll();
        }
        log.info("[ai-bootstrap] 管理员预置绑定完成，新建 {} 条", created);
    }
}
