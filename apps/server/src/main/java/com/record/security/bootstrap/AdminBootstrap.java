package com.record.security.bootstrap;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.common.config.AppProperties;
import com.record.common.enums.CommonStatus;
import com.record.common.enums.CredentialType;
import com.record.modules.auth.mapper.AccountCredentialMapper;
import com.record.modules.auth.mapper.AccountMapper;
import com.record.modules.auth.model.entity.Account;
import com.record.modules.auth.model.entity.AccountCredential;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 启动引导：管理员确定 + 结构补齐。
 *
 * <p>管理员口径已改为 sys_account.is_admin（角色表已删），本类按优先级做两件事：</p>
 * <ol>
 *   <li>结构补齐（幂等，存量库兼容）：sys_account.is_admin 列、sys_account_menu 表；</li>
 *   <li>管理员提权：app.security.admin-phone 指定的手机号账号 is_admin=1；
 *       未配置手机号时退回 bootstrap-admin-username，按用户名凭证查找/创建并提权。</li>
 * </ol>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    private final AccountMapper accountMapper;
    private final AccountCredentialMapper credentialMapper;
    private final AppProperties appProperties;
    private final JdbcTemplate jdbcTemplate;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureSchema();
        promoteAdmin();
    }

    /** 存量库没有 is_admin 列 / sys_account_menu 表时补齐（新库由 V1 基线直接建好）。 */
    private void ensureSchema() {
        Integer columnExists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.COLUMNS "
                        + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_account' AND COLUMN_NAME = 'is_admin'",
                Integer.class);
        if (columnExists == null || columnExists == 0) {
            jdbcTemplate.execute("ALTER TABLE `sys_account` ADD COLUMN `is_admin` TINYINT NOT NULL DEFAULT 0 "
                    + "COMMENT '是否系统管理员：1=管理员（全菜单+系统管理）0=普通用户（按 sys_account_menu 分配菜单）' "
                    + "AFTER `merged_into_account_id`");
            log.info("[bootstrap] sys_account.is_admin 列已补齐");
        }
        jdbcTemplate.execute(
                "CREATE TABLE IF NOT EXISTS `sys_account_menu` ("
                        + "`id` BIGINT NOT NULL COMMENT '主键 ID', "
                        + "`account_id` BIGINT NOT NULL COMMENT '账号 ID（sys_account.id）', "
                        + "`menu_id` BIGINT NOT NULL COMMENT '菜单 ID（sys_menu.id）', "
                        + "PRIMARY KEY (`id`), "
                        + "UNIQUE KEY `uk_sys_account_menu` (`account_id`, `menu_id`), "
                        + "KEY `idx_sys_account_menu_menu_id` (`menu_id`)"
                        + ") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci "
                        + "COMMENT='账号-菜单分配表（普通用户进后台的可见菜单，逐账号分配）'");
    }

    private void promoteAdmin() {
        AppProperties.Security security = appProperties.getSecurity();
        String phone = security.getAdminPhone();

        Long accountId = null;
        if (phone != null && !phone.isBlank()) {
            AccountCredential credential = credentialMapper.selectOne(new LambdaQueryWrapper<AccountCredential>()
                    .eq(AccountCredential::getCredentialType, CredentialType.PHONE)
                    .eq(AccountCredential::getIdentifier, phone.trim())
                    .last("LIMIT 1"));
            if (credential != null) {
                accountId = credential.getAccountId();
            } else {
                log.warn("[bootstrap] admin-phone {} 未绑定任何账号，跳过提权（该手机号注册/绑定后下次启动生效）", phone);
            }
        }

        if (accountId == null) {
            String username = security.getBootstrapAdminUsername();
            String password = security.getBootstrapAdminPassword();
            if (username == null || username.isBlank()) {
                log.info("[bootstrap] 未配置 admin-phone 与 bootstrap-admin-username，跳过管理员引导");
                return;
            }
            AccountCredential credential = credentialMapper.selectOne(new LambdaQueryWrapper<AccountCredential>()
                    .eq(AccountCredential::getCredentialType, CredentialType.USERNAME)
                    .eq(AccountCredential::getIdentifier, username)
                    .last("LIMIT 1"));
            if (credential == null) {
                Account admin = new Account();
                admin.setNickname(username);
                admin.setStatus(CommonStatus.ENABLED);
                admin.setTimezone("Asia/Shanghai");
                admin.setPasswordHash(PASSWORD_ENCODER.encode(password));
                admin.setIsAdmin(true);
                accountMapper.insert(admin);

                AccountCredential created = new AccountCredential();
                created.setAccountId(admin.getId());
                created.setCredentialType(CredentialType.USERNAME);
                created.setIdentifier(username);
                created.setBoundAt(LocalDateTime.now());
                created.setStatus(CommonStatus.ENABLED);
                credentialMapper.insert(created);
                log.info("[bootstrap] 管理员账号已创建 username={} accountId={}", username, admin.getId());
                return;
            }
            accountId = credential.getAccountId();
        }

        Account account = accountMapper.selectById(accountId);
        if (account == null) {
            log.warn("[bootstrap] 凭证指向的账号不存在 accountId={}，跳过提权", accountId);
            return;
        }
        if (!Boolean.TRUE.equals(account.getIsAdmin())) {
            jdbcTemplate.update("UPDATE `sys_account` SET `is_admin` = 1 WHERE `id` = ?", accountId);
            log.info("[bootstrap] 账号已提权为系统管理员 accountId={}", accountId);
        }
    }
}
