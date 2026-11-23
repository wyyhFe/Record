package com.record.security.bootstrap;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.common.config.AppProperties;
import com.record.common.enums.CommonStatus;
import com.record.common.enums.CredentialType;
import com.record.modules.auth.mapper.AccountCredentialMapper;
import com.record.modules.auth.mapper.AccountMapper;
import com.record.modules.auth.model.entity.Account;
import com.record.modules.auth.model.entity.AccountCredential;
import com.record.modules.system.mapper.UserRoleMapper;
import com.record.modules.system.model.entity.UserRole;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 启动引导：确保管理员账号存在。
 *
 * <p>新库（recordlife）种子只含角色/菜单，不含管理员账号。首次启动时按
 * app.security.bootstrap-admin-username/password 创建账号 + USERNAME 凭证 + admin 角色；
 * 已存在则仅补齐缺失的 admin 角色，保证幂等。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    /** V1 种子 sys_role id=1 admin。 */
    private static final long ROLE_ADMIN_ID = 1L;

    private static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    private final AccountMapper accountMapper;
    private final AccountCredentialMapper credentialMapper;
    private final UserRoleMapper userRoleMapper;
    private final AppProperties appProperties;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        AppProperties.Security security = appProperties.getSecurity();
        String username = security.getBootstrapAdminUsername();
        String password = security.getBootstrapAdminPassword();

        AccountCredential credential = credentialMapper.selectOne(new LambdaQueryWrapper<AccountCredential>()
                .eq(AccountCredential::getCredentialType, CredentialType.USERNAME)
                .eq(AccountCredential::getIdentifier, username)
                .last("LIMIT 1"));

        long accountId;
        if (credential == null) {
            Account admin = new Account();
            admin.setNickname(username);
            admin.setStatus(CommonStatus.ENABLED);
            admin.setTimezone("Asia/Shanghai");
            admin.setPasswordHash(PASSWORD_ENCODER.encode(password));
            accountMapper.insert(admin);

            AccountCredential created = new AccountCredential();
            created.setAccountId(admin.getId());
            created.setCredentialType(CredentialType.USERNAME);
            created.setIdentifier(username);
            created.setBoundAt(LocalDateTime.now());
            created.setStatus(CommonStatus.ENABLED);
            credentialMapper.insert(created);
            accountId = admin.getId();
            log.info("[bootstrap] 管理员账号已创建 username={} accountId={}", username, accountId);
        } else {
            accountId = credential.getAccountId();
        }

        Long roleCount = userRoleMapper.selectCount(new LambdaQueryWrapper<UserRole>()
                .eq(UserRole::getAccountId, accountId)
                .eq(UserRole::getRoleId, ROLE_ADMIN_ID));
        if (roleCount == null || roleCount == 0) {
            UserRole userRole = new UserRole();
            userRole.setAccountId(accountId);
            userRole.setRoleId(ROLE_ADMIN_ID);
            userRoleMapper.insert(userRole);
            log.info("[bootstrap] 已补齐 admin 角色 accountId={}", accountId);
        }
    }
}
