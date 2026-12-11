package com.record.modules.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.common.config.AppProperties;
import com.record.common.constant.RedisKeyConstants;
import com.record.common.enums.CommonStatus;
import com.record.common.enums.CredentialType;
import com.record.common.enums.DevicePlatform;
import com.record.common.exception.BusinessException;
import com.record.common.exception.ErrorCode;
import com.record.integration.oauth.OAuthProvider;
import com.record.integration.oauth.OAuthProviderRegistry;
import com.record.integration.oauth.OAuthUserInfo;
import com.record.modules.auth.mapper.AccountClaimLogMapper;
import com.record.modules.auth.mapper.AccountCredentialMapper;
import com.record.modules.auth.mapper.AccountMapper;
import com.record.modules.auth.mapper.DeviceMapper;
import com.record.modules.auth.mapper.IdentityBindingMapper;
import com.record.modules.auth.model.DeviceContext;
import com.record.modules.auth.model.OAuthStateContext;
import com.record.modules.auth.model.dto.AdminLoginRequest;
import com.record.modules.auth.model.dto.ChangePasswordRequest;
import com.record.modules.auth.model.dto.PasswordForgotRequest;
import com.record.modules.auth.model.dto.PasswordResetRequest;
import com.record.modules.auth.model.dto.PhoneLoginRequest;
import com.record.modules.auth.model.dto.RefreshTokenRequest;
import com.record.modules.auth.model.dto.RegisterRequest;
import com.record.modules.auth.model.entity.Account;
import com.record.modules.auth.model.entity.AccountClaimLog;
import com.record.modules.auth.model.entity.AccountCredential;
import com.record.modules.auth.model.entity.Device;
import com.record.modules.auth.model.entity.IdentityBinding;
import com.record.modules.auth.model.vo.AccountProfileVO;
import com.record.modules.auth.model.vo.AuthTokenVO;
import com.record.modules.auth.model.vo.DeviceVO;
import com.record.modules.auth.model.vo.ForgotOptionVO;
import com.record.modules.auth.model.vo.IdentityVO;
import com.record.modules.auth.model.vo.OAuthAuthorizeUrlVO;
import com.record.modules.auth.service.AuthService;
import com.record.modules.auth.service.OAuthStateService;
import com.record.modules.auth.service.SessionService;
import com.record.modules.system.mapper.UserRoleMapper;
import com.record.modules.system.model.entity.UserRole;
import com.record.modules.system.service.RoleService;
import com.record.security.service.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 认证服务实现（唯一契约源：docs/h5-refactor/02-认证契约.md）。
 *
 * <p>账号模型（D1）：sys_account 纯档案 + sys_credential 登录标识 + sys_identity_binding 第三方绑定；
 * 密码是账号属性（sys_account.password_hash），不是凭证。</p>
 *
 * <p>会话（D2 多端）：JWT claims {aid, did, sid, typ}；Redis key record:session:{accountId}:{deviceId}；
 * 业务请求只验 JWT；refresh/logout 必带 X-Client-Device。</p>
 *
 * <p>收养（D9/D12）：BIND 意图撞上"幽灵账号"（无密码、无凭证、业务写入 0）时自动收养，
 * 否则 40901 引导走管理后台合并。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    /** H5 注册默认角色（V1 种子 sys_role id=3 user）。 */
    private static final long ROLE_USER_ID = 3L;
    /** 登录限流窗口：10 分钟。 */
    private static final Duration LOGIN_RATE_WINDOW = Duration.ofMinutes(10);
    /** 登录限流阈值：同 IP+标识 10 分钟内 5 次。 */
    private static final long LOGIN_RATE_LIMIT = 5L;
    /** resetToken 有效期：10 分钟。 */
    private static final Duration RESET_TOKEN_TTL = Duration.ofMinutes(10);

    /** 密码哈希器（BCrypt，无状态，可静态复用）。 */
    private static final PasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    /** 幽灵收养前统计业务写入的表（D12；表随 V1 建于新库，列名 account_id）。 */
    private static final List<String> BUSINESS_WRITE_TABLES = List.of(
            "biz_diary",
            "biz_ledger_entry",
            "biz_checkin_record",
            "biz_memorial_day",
            "biz_knowledge_base"
    );

    private final AccountMapper accountMapper;
    private final AccountCredentialMapper credentialMapper;
    private final IdentityBindingMapper bindingMapper;
    private final AccountClaimLogMapper claimLogMapper;
    private final DeviceMapper deviceMapper;
    private final UserRoleMapper userRoleMapper;
    private final RoleService roleService;
    private final OAuthProviderRegistry providerRegistry;
    private final OAuthStateService oAuthStateService;
    private final SessionService sessionService;
    private final JwtTokenProvider jwtTokenProvider;
    private final AppProperties appProperties;
    private final org.springframework.data.redis.core.StringRedisTemplate redisTemplate;
    private final JdbcTemplate jdbcTemplate;

    // =====================================================================
    // 注册 / 登录
    // =====================================================================

    @Override
    @Transactional
    public AuthTokenVO register(RegisterRequest request, DeviceContext device) {
        String phone = request.getPhone().trim();
        if (credentialMapper.selectCount(new LambdaQueryWrapper<AccountCredential>()
                .eq(AccountCredential::getCredentialType, CredentialType.PHONE)
                .eq(AccountCredential::getIdentifier, phone)) > 0) {
            throw new BusinessException(ErrorCode.AUTH_PHONE_TAKEN);
        }

        Account account = new Account();
        account.setNickname(request.getNickname() == null || request.getNickname().isBlank()
                ? maskPhone(phone)
                : request.getNickname().trim());
        account.setStatus(CommonStatus.ENABLED);
        account.setTimezone("Asia/Shanghai");
        account.setPasswordHash(PASSWORD_ENCODER.encode(request.getPassword()));
        accountMapper.insert(account);

        AccountCredential credential = new AccountCredential();
        credential.setAccountId(account.getId());
        credential.setCredentialType(CredentialType.PHONE);
        credential.setIdentifier(phone);
        credential.setBoundAt(LocalDateTime.now());
        credential.setStatus(CommonStatus.ENABLED);
        credentialMapper.insert(credential);

        UserRole userRole = new UserRole();
        userRole.setAccountId(account.getId());
        userRole.setRoleId(ROLE_USER_ID);
        userRoleMapper.insert(userRole);

        log.info("[auth] 账号注册成功 accountId={}", account.getId());
        return issueSession(account, device);
    }

    @Override
    public AuthTokenVO phoneLogin(PhoneLoginRequest request, DeviceContext device) {
        String phone = request.getPhone().trim();
        checkLoginRate(device == null ? null : device.getIp(), phone);

        Account account = findAccountByCredential(CredentialType.PHONE, phone);
        verifyPasswordLogin(account, request.getPassword());
        clearLoginRate(device == null ? null : device.getIp(), phone);
        return issueSession(account, device);
    }

    @Override
    public AuthTokenVO adminLogin(AdminLoginRequest request, DeviceContext device) {
        String username = request.getUsername().trim();
        checkLoginRate(device == null ? null : device.getIp(), username);

        Account account = findAccountByCredential(CredentialType.USERNAME, username);
        verifyPasswordLogin(account, request.getPassword());
        // 所有账号都可以登录后台：user 角色看到 C 端形态，admin/editor 看到管理台形态
        clearLoginRate(device == null ? null : device.getIp(), username);
        return issueSession(account, device);
    }

    @Override
    public AuthTokenVO refresh(RefreshTokenRequest request, DeviceContext device) {
        requireDevice(device);
        JwtTokenProvider.JwtPayload payload = jwtTokenProvider.parse(request.getRefreshToken());
        if (!payload.isRefresh()) {
            throw new BusinessException(ErrorCode.AUTH_REFRESH_INVALID);
        }
        if (!payload.getDeviceId().equals(device.getDeviceId())) {
            // 设备不匹配（token 与请求头不一致）
            throw new BusinessException(ErrorCode.AUTH_REFRESH_INVALID);
        }

        Device deviceRow = findDeviceRow(payload.getAccountId(), payload.getDeviceId());
        if (deviceRow == null || deviceRow.getStatus() != CommonStatus.ENABLED) {
            throw new BusinessException(ErrorCode.AUTH_DEVICE_REVOKED);
        }

        String newRefreshToken = jwtTokenProvider.createRefreshToken(
                payload.getAccountId(), payload.getDeviceId(), payload.getSessionId());
        sessionService.validateAndRotate(payload.getAccountId(), payload.getDeviceId(),
                payload.getSessionId(), request.getRefreshToken(), newRefreshToken);

        Account account = requireAccount(payload.getAccountId());
        String accessToken = jwtTokenProvider.createAccessToken(
                payload.getAccountId(), payload.getDeviceId(), payload.getSessionId());
        return buildTokenResponse(account, accessToken, newRefreshToken);
    }

    @Override
    public void logout(Long accountId, DeviceContext device) {
        requireDevice(device);
        sessionService.revoke(accountId, device.getDeviceId());
    }

    // =====================================================================
    // 资料 / 密码
    // =====================================================================

    @Override
    public AccountProfileVO me(Long accountId) {
        Account account = requireAccount(accountId);
        AccountProfileVO vo = new AccountProfileVO();
        vo.setAccountId(account.getId());
        vo.setNickname(account.getNickname());
        vo.setAvatarPath(account.getAvatarPath());
        vo.setGender(account.getGender() == null ? null : account.getGender().getCode());
        vo.setHasPassword(account.getPasswordHash() != null);
        vo.setTimezone(account.getTimezone());

        AccountCredential phone = credentialMapper.selectOne(new LambdaQueryWrapper<AccountCredential>()
                .eq(AccountCredential::getAccountId, accountId)
                .eq(AccountCredential::getCredentialType, CredentialType.PHONE)
                .eq(AccountCredential::getStatus, CommonStatus.ENABLED)
                .last("LIMIT 1"));
        vo.setPhone(phone == null ? null : maskPhone(phone.getIdentifier()));
        vo.setIdentities(listIdentities(accountId));
        return vo;
    }

    @Override
    public void changePassword(Long accountId, ChangePasswordRequest request) {
        Account account = requireAccount(accountId);
        if (account.getPasswordHash() != null) {
            String oldPassword = request.getOldPassword();
            if (oldPassword == null || oldPassword.isBlank()
                    || !PASSWORD_ENCODER.matches(oldPassword, account.getPasswordHash())) {
                throw new BusinessException(ErrorCode.AUTH_CREDENTIAL_INVALID, "旧密码不正确");
            }
        }
        // OAuth-only 账号首次设置密码：跳过旧密码校验（02-认证契约 §5）
        Account update = new Account();
        update.setId(account.getId());
        update.setPasswordHash(PASSWORD_ENCODER.encode(request.getNewPassword()));
        accountMapper.updateById(update);
        log.info("[auth] 密码变更成功 accountId={} oauthFirstSet={}", accountId, account.getPasswordHash() == null);
    }

    // =====================================================================
    // 找回密码（D8：无验证码，用"手机号归属 = 第三方身份"核验）
    // =====================================================================

    @Override
    public List<ForgotOptionVO> forgotOptions(String phone) {
        Account account = findAccountByCredential(CredentialType.PHONE, requireValidPhone(phone));
        if (account == null) {
            // 不暴露账号是否存在
            return List.of();
        }
        return bindingMapper.selectList(new LambdaQueryWrapper<IdentityBinding>()
                        .eq(IdentityBinding::getAccountId, account.getId())
                        .eq(IdentityBinding::getStatus, CommonStatus.ENABLED))
                .stream()
                .map(binding -> ForgotOptionVO.builder()
                        .provider(binding.getProvider())
                        .label(providerLabel(binding.getProvider()))
                        .build())
                .toList();
    }

    @Override
    public String buildForgotAuthorizeUrl(PasswordForgotRequest request) {
        String phone = requireValidPhone(request.getPhone());
        String providerName = normalizeProvider(request.getProvider());
        Account account = findAccountByCredential(CredentialType.PHONE, phone);
        IdentityBinding binding = account == null ? null : bindingMapper.selectOne(
                new LambdaQueryWrapper<IdentityBinding>()
                        .eq(IdentityBinding::getAccountId, account.getId())
                        .eq(IdentityBinding::getProvider, providerName)
                        .eq(IdentityBinding::getStatus, CommonStatus.ENABLED)
                        .last("LIMIT 1"));
        if (binding == null) {
            throw new BusinessException(ErrorCode.AUTH_RESET_MISMATCH);
        }
        String state = oAuthStateService.issueResetState(providerName, account.getId());
        return oauthProvider(providerName).buildAuthorizationUrl(state);
    }

    @Override
    public String consumeForgotCallback(String provider, Long accountId, String code) {
        String providerName = normalizeProvider(provider);
        OAuthUserInfo userInfo = oauthProvider(providerName).handleCallback(code);
        IdentityBinding binding = bindingMapper.selectOne(new LambdaQueryWrapper<IdentityBinding>()
                .eq(IdentityBinding::getAccountId, accountId)
                .eq(IdentityBinding::getProvider, providerName)
                .eq(IdentityBinding::getStatus, CommonStatus.ENABLED)
                .last("LIMIT 1"));
        if (binding == null || !binding.getProviderUserId().equals(userInfo.getProviderUserId())) {
            // 手机号与第三方身份不匹配（40011）
            throw new BusinessException(ErrorCode.AUTH_RESET_MISMATCH);
        }
        String resetToken = UUID.randomUUID().toString().replace("-", "");
        redisTemplate.opsForValue().set(
                RedisKeyConstants.PASSWORD_RESET_TOKEN + resetToken,
                String.valueOf(accountId),
                RESET_TOKEN_TTL);
        return resetToken;
    }

    @Override
    public void resetPassword(PasswordResetRequest request) {
        String key = RedisKeyConstants.PASSWORD_RESET_TOKEN + request.getResetToken();
        String accountIdText = redisTemplate.opsForValue().get(key);
        redisTemplate.delete(key);
        if (accountIdText == null) {
            throw new BusinessException(ErrorCode.AUTH_TICKET_INVALID);
        }
        Account account = requireAccount(Long.parseLong(accountIdText));
        Account update = new Account();
        update.setId(account.getId());
        update.setPasswordHash(PASSWORD_ENCODER.encode(request.getNewPassword()));
        accountMapper.updateById(update);
        // 重置密码后踢出全部会话（02-认证契约 §6）
        sessionService.revokeAll(account.getId());
        log.info("[auth] 密码重置成功 accountId={}", account.getId());
    }

    // =====================================================================
    // 第三方绑定管理
    // =====================================================================

    @Override
    public List<IdentityVO> listIdentities(Long accountId) {
        return bindingMapper.selectList(new LambdaQueryWrapper<IdentityBinding>()
                        .eq(IdentityBinding::getAccountId, accountId)
                        .eq(IdentityBinding::getStatus, CommonStatus.ENABLED)
                        .orderByDesc(IdentityBinding::getBoundAt))
                .stream()
                .map(binding -> IdentityVO.builder()
                        .id(binding.getId())
                        .provider(binding.getProvider())
                        .providerUserId(maskProviderUserId(binding.getProviderUserId()))
                        .nickname(binding.getNickname())
                        .avatarUrl(binding.getAvatarUrl())
                        .boundAt(binding.getBoundAt())
                        .build())
                .toList();
    }

    @Override
    @Transactional
    public void unbindIdentity(Long accountId, String provider) {
        String providerName = normalizeProvider(provider);
        long credentialCount = credentialMapper.selectCount(new LambdaQueryWrapper<AccountCredential>()
                .eq(AccountCredential::getAccountId, accountId)
                .eq(AccountCredential::getStatus, CommonStatus.ENABLED));
        long bindingCount = bindingMapper.selectCount(new LambdaQueryWrapper<IdentityBinding>()
                .eq(IdentityBinding::getAccountId, accountId)
                .eq(IdentityBinding::getStatus, CommonStatus.ENABLED));
        // 守卫：至少保留一种可登录方式（40008，防自我锁死）
        if (credentialCount == 0 && bindingCount <= 1) {
            throw new BusinessException(ErrorCode.AUTH_LAST_LOGIN_METHOD);
        }
        bindingMapper.delete(new LambdaQueryWrapper<IdentityBinding>()
                .eq(IdentityBinding::getAccountId, accountId)
                .eq(IdentityBinding::getProvider, providerName));
    }

    // =====================================================================
    // 设备管理
    // =====================================================================

    @Override
    public List<DeviceVO> listDevices(Long accountId, DeviceContext device) {
        String currentKey = device == null ? null : device.getDeviceId();
        return deviceMapper.selectList(new LambdaQueryWrapper<Device>()
                        .eq(Device::getAccountId, accountId)
                        .orderByDesc(Device::getLastLoginAt))
                .stream()
                .map(row -> {
                    DeviceVO vo = new DeviceVO();
                    vo.setId(row.getId());
                    vo.setPlatform(row.getPlatform() == null ? null : row.getPlatform().getCode());
                    vo.setPlatformName(row.getPlatform() == null ? null : row.getPlatform().name());
                    vo.setDeviceName(row.getDeviceName());
                    vo.setLastIp(row.getLastIp());
                    vo.setLastLoginAt(row.getLastLoginAt());
                    vo.setCurrent(currentKey != null && currentKey.equals(row.getDeviceKey()));
                    return vo;
                })
                .toList();
    }

    @Override
    public void removeDevice(Long accountId, Long deviceId, DeviceContext device) {
        Device row = deviceMapper.selectById(deviceId);
        if (row == null || !row.getAccountId().equals(accountId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "设备不存在");
        }
        if (device != null && row.getDeviceKey().equals(device.getDeviceId())) {
            throw new BusinessException(ErrorCode.AUTH_PARAM_ERROR, "不能移除当前设备");
        }
        deviceMapper.deleteById(deviceId);
        sessionService.revoke(accountId, row.getDeviceKey());
    }

    @Override
    public int cleanUnknownDevices(Long accountId, DeviceContext device) {
        requireDevice(device);
        LambdaQueryWrapper<Device> wrapper = new LambdaQueryWrapper<Device>()
                .eq(Device::getAccountId, accountId)
                .ne(Device::getDeviceKey, device.getDeviceId())
                .and(w -> w.isNull(Device::getDeviceName).or().eq(Device::getDeviceName, ""));
        List<Device> rows = deviceMapper.selectList(wrapper);
        if (rows.isEmpty()) {
            return 0;
        }
        deviceMapper.delete(wrapper);
        // 设备行删除后 refresh 会判定设备失效，无需逐个 revoke Redis 会话
        log.info("[auth] 清理历史未知设备 accountId={} count={}", accountId, rows.size());
        return rows.size();
    }

    // =====================================================================
    // OAuth（LOGIN / BIND / RESET_PASSWORD 三意图）
    // =====================================================================

    @Override
    public String buildLoginAuthorizeUrl(String provider, String client,
                                         String deviceId, String platform, String deviceName) {
        String providerName = normalizeProvider(provider);
        OAuthStateContext.Client clientType = "ADMIN".equalsIgnoreCase(client)
                ? OAuthStateContext.Client.ADMIN : OAuthStateContext.Client.WEB;
        String state = oAuthStateService.issueLoginState(providerName, clientType,
                deviceId, platform, deviceName);
        return oauthProvider(providerName).buildAuthorizationUrl(state);
    }

    @Override
    public OAuthAuthorizeUrlVO buildBindAuthorizeUrl(String provider, Long accountId) {
        String providerName = normalizeProvider(provider);
        String state = oAuthStateService.issueBindState(providerName, accountId);
        String url = oauthProvider(providerName).buildAuthorizationUrl(state);
        return OAuthAuthorizeUrlVO.builder().authorizeUrl(url).build();
    }

    @Override
    public AuthTokenVO oauthLogin(String provider, String code, DeviceContext device) {
        String providerName = normalizeProvider(provider);
        OAuthUserInfo userInfo = oauthProvider(providerName).handleCallback(code);

        IdentityBinding binding = bindingMapper.selectOne(new LambdaQueryWrapper<IdentityBinding>()
                .eq(IdentityBinding::getProvider, providerName)
                .eq(IdentityBinding::getProviderUserId, userInfo.getProviderUserId())
                .last("LIMIT 1"));
        if (binding == null) {
            // 首次第三方登录：创建新账号（含幽灵账号场景，D9）
            Account account = createAccountFromOAuth(userInfo);
            IdentityBinding created = new IdentityBinding();
            created.setAccountId(account.getId());
            created.setProvider(providerName);
            created.setProviderUserId(userInfo.getProviderUserId());
            created.setNickname(userInfo.getNickname());
            created.setAvatarUrl(userInfo.getAvatarUrl());
            created.setBoundAt(LocalDateTime.now());
            created.setStatus(CommonStatus.ENABLED);
            bindingMapper.insert(created);
            log.info("[auth] OAuth 首登建号 accountId={} provider={}", account.getId(), providerName);
            return issueSession(account, device);
        }

        Account account = requireAccount(binding.getAccountId());
        return issueSession(account, device);
    }

    @Override
    @Transactional
    public void bindIdentity(Long accountId, String provider, String code) {
        String providerName = normalizeProvider(provider);
        OAuthUserInfo userInfo = oauthProvider(providerName).handleCallback(code);

        IdentityBinding existing = bindingMapper.selectOne(new LambdaQueryWrapper<IdentityBinding>()
                .eq(IdentityBinding::getProvider, providerName)
                .eq(IdentityBinding::getProviderUserId, userInfo.getProviderUserId())
                .last("LIMIT 1"));

        if (existing != null) {
            if (existing.getAccountId().equals(accountId)) {
                // 幂等：已绑定本人
                return;
            }
            Account ghost = accountMapper.selectById(existing.getAccountId());
            if (isGhost(ghost)) {
                adoptGhost(existing, ghost, accountId, providerName, userInfo);
                return;
            }
            // 他人真实账号占用（D12 > 0）→ 引导管理后台合并
            throw new BusinessException(ErrorCode.AUTH_MERGE_REQUIRED);
        }

        // 未被占用：同平台已有绑定则原位换绑（uk_account_provider），否则新插
        IdentityBinding mine = bindingMapper.selectOne(new LambdaQueryWrapper<IdentityBinding>()
                .eq(IdentityBinding::getAccountId, accountId)
                .eq(IdentityBinding::getProvider, providerName)
                .last("LIMIT 1"));
        if (mine != null) {
            mine.setProviderUserId(userInfo.getProviderUserId());
            mine.setNickname(userInfo.getNickname());
            mine.setAvatarUrl(userInfo.getAvatarUrl());
            mine.setBoundAt(LocalDateTime.now());
            bindingMapper.updateById(mine);
        } else {
            IdentityBinding created = new IdentityBinding();
            created.setAccountId(accountId);
            created.setProvider(providerName);
            created.setProviderUserId(userInfo.getProviderUserId());
            created.setNickname(userInfo.getNickname());
            created.setAvatarUrl(userInfo.getAvatarUrl());
            created.setBoundAt(LocalDateTime.now());
            created.setStatus(CommonStatus.ENABLED);
            bindingMapper.insert(created);
        }
    }

    // =====================================================================
    // 私有工具
    // =====================================================================

    /** 签发会话（设备 upsert → 双 token → Redis 会话 → 组装响应）。 */
    private AuthTokenVO issueSession(Account account, DeviceContext device) {
        Device deviceRow = upsertDevice(account.getId(), device);
        String sessionId = UUID.randomUUID().toString().replace("-", "");
        String accessToken = jwtTokenProvider.createAccessToken(account.getId(), deviceRow.getDeviceKey(), sessionId);
        String refreshToken = jwtTokenProvider.createRefreshToken(account.getId(), deviceRow.getDeviceKey(), sessionId);
        sessionService.store(account.getId(), deviceRow.getDeviceKey(), sessionId, refreshToken);
        return buildTokenResponse(account, accessToken, refreshToken);
    }

    private AuthTokenVO buildTokenResponse(Account account, String accessToken, String refreshToken) {
        return AuthTokenVO.builder()
                .accountId(account.getId())
                .nickname(account.getNickname())
                .avatarPath(account.getAvatarPath())
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .expiresIn(appProperties.getSecurity().getJwt().getAccessTokenExpireMinutes() * 60)
                .roles(roleService.getRoleNamesByAccountId(account.getId()))
                .permissions(roleService.getPermissionCodesByAccountId(account.getId()))
                .hasPassword(account.getPasswordHash() != null)
                .requirePasswordChange(false)
                .build();
    }

    /** 设备 upsert：存在则刷新登录信息，不存在则建行；DISABLED 设备拒绝登录（40103）。 */
    private Device upsertDevice(long accountId, DeviceContext device) {
        DeviceContext ctx = device == null ? DeviceContext.builder().build() : device;
        String deviceKey = ctx.getDeviceId() == null || ctx.getDeviceId().isBlank()
                ? UUID.randomUUID().toString().replace("-", "")
                : ctx.getDeviceId().trim();
        DevicePlatform platform = ctx.getPlatform() == null ? DevicePlatform.WEB : ctx.getPlatform();

        Device existing = deviceMapper.selectOne(new LambdaQueryWrapper<Device>()
                .eq(Device::getAccountId, accountId)
                .eq(Device::getDeviceKey, deviceKey)
                .last("LIMIT 1"));
        if (existing == null) {
            Device created = new Device();
            created.setAccountId(accountId);
            created.setDeviceKey(deviceKey);
            created.setDeviceName(ctx.getDeviceName());
            created.setPlatform(platform);
            created.setLastLoginAt(LocalDateTime.now());
            created.setLastIp(ctx.getIp());
            created.setUserAgent(ctx.getUserAgent());
            created.setStatus(CommonStatus.ENABLED);
            deviceMapper.insert(created);
            return created;
        }
        if (existing.getStatus() != CommonStatus.ENABLED) {
            throw new BusinessException(ErrorCode.AUTH_DEVICE_REVOKED);
        }
        Device update = new Device();
        update.setId(existing.getId());
        update.setLastLoginAt(LocalDateTime.now());
        update.setLastIp(ctx.getIp());
        if (ctx.getDeviceName() != null && !ctx.getDeviceName().isBlank()) {
            update.setDeviceName(ctx.getDeviceName());
        }
        // UA 可能为空（非浏览器客户端）：空值不回写，避免把上次留存的原文冲掉
        if (ctx.getUserAgent() != null && !ctx.getUserAgent().isBlank()) {
            update.setUserAgent(ctx.getUserAgent());
        }
        deviceMapper.updateById(update);
        existing.setLastLoginAt(update.getLastLoginAt());
        existing.setLastIp(update.getLastIp());
        return existing;
    }

    private Device findDeviceRow(long accountId, String deviceKey) {
        return deviceMapper.selectOne(new LambdaQueryWrapper<Device>()
                .eq(Device::getAccountId, accountId)
                .eq(Device::getDeviceKey, deviceKey)
                .last("LIMIT 1"));
    }

    private Account findAccountByCredential(CredentialType type, String identifier) {
        AccountCredential credential = credentialMapper.selectOne(new LambdaQueryWrapper<AccountCredential>()
                .eq(AccountCredential::getCredentialType, type)
                .eq(AccountCredential::getIdentifier, identifier)
                .eq(AccountCredential::getStatus, CommonStatus.ENABLED)
                .last("LIMIT 1"));
        if (credential == null) {
            return null;
        }
        Account account = accountMapper.selectById(credential.getAccountId());
        // 被合并走的账号不再可用
        if (account != null && account.getMergedIntoAccountId() != null) {
            return null;
        }
        return account;
    }

    /** 密码登录统一校验（模糊提示，不区分"没注册"与"密码错"）。 */
    private void verifyPasswordLogin(Account account, String rawPassword) {
        if (account == null || account.getPasswordHash() == null
                || !PASSWORD_ENCODER.matches(rawPassword, account.getPasswordHash())) {
            throw new BusinessException(ErrorCode.AUTH_CREDENTIAL_INVALID);
        }
        if (account.getStatus() != CommonStatus.ENABLED) {
            throw new BusinessException(ErrorCode.AUTH_ACCOUNT_DISABLED);
        }
    }

    private void checkLoginRate(String ip, String identifier) {
        String key = RedisKeyConstants.LOGIN_RATE_LIMIT + (ip == null || ip.isBlank() ? "unknown" : ip)
                + ":" + identifier;
        Long count = redisTemplate.opsForValue().increment(key);
        if (count != null && count == 1L) {
            redisTemplate.expire(key, LOGIN_RATE_WINDOW);
        }
        if (count != null && count > LOGIN_RATE_LIMIT) {
            throw new BusinessException(ErrorCode.AUTH_RATE_LIMITED);
        }
    }

    private void clearLoginRate(String ip, String identifier) {
        redisTemplate.delete(RedisKeyConstants.LOGIN_RATE_LIMIT
                + (ip == null || ip.isBlank() ? "unknown" : ip) + ":" + identifier);
    }

    /** 幽灵账号判定（D9 + D12）：无密码、无凭证、业务写入 0、未被合并、状态正常。 */
    private boolean isGhost(Account account) {
        if (account == null || account.getMergedIntoAccountId() != null) {
            return false;
        }
        if (account.getPasswordHash() != null) {
            return false;
        }
        if (credentialMapper.selectCount(new LambdaQueryWrapper<AccountCredential>()
                .eq(AccountCredential::getAccountId, account.getId())) > 0) {
            return false;
        }
        return countBusinessWrites(account.getId()) == 0;
    }

    /** 收养：绑定迁挂 + 幽灵置 MERGED + 审计落库（D9）。 */
    private void adoptGhost(IdentityBinding binding, Account ghost, long targetAccountId,
                            String providerName, OAuthUserInfo userInfo) {
        binding.setAccountId(targetAccountId);
        binding.setNickname(userInfo.getNickname());
        binding.setAvatarUrl(userInfo.getAvatarUrl());
        bindingMapper.updateById(binding);

        Account mergeUpdate = new Account();
        mergeUpdate.setId(ghost.getId());
        mergeUpdate.setStatus(CommonStatus.DISABLED);
        mergeUpdate.setMergedIntoAccountId(targetAccountId);
        accountMapper.updateById(mergeUpdate);

        AccountClaimLog claimLog = new AccountClaimLog();
        claimLog.setOrphanAccountId(ghost.getId());
        claimLog.setTargetAccountId(targetAccountId);
        claimLog.setProvider(providerName);
        claimLog.setProviderUserId(binding.getProviderUserId());
        claimLog.setClaimedAt(LocalDateTime.now());
        claimLogMapper.insert(claimLog);
        log.info("[auth] 幽灵账号收养完成 ghost={} -> target={} provider={}",
                ghost.getId(), targetAccountId, providerName);
    }

    /** OAuth 首登建号。 */
    private Account createAccountFromOAuth(OAuthUserInfo userInfo) {
        Account account = new Account();
        account.setNickname(userInfo.getNickname() == null || userInfo.getNickname().isBlank()
                ? "用户" + UUID.randomUUID().toString().substring(0, 4)
                : userInfo.getNickname());
        account.setAvatarPath(userInfo.getAvatarUrl());
        account.setStatus(CommonStatus.ENABLED);
        account.setTimezone("Asia/Shanghai");
        accountMapper.insert(account);

        UserRole userRole = new UserRole();
        userRole.setAccountId(account.getId());
        userRole.setRoleId(ROLE_USER_ID);
        userRoleMapper.insert(userRole);
        return account;
    }

    /** 业务写入计数（D12；单表失败按 0 计，避免迁移期一票否决）。 */
    private long countBusinessWrites(long accountId) {
        long total = 0;
        for (String table : BUSINESS_WRITE_TABLES) {
            try {
                Long count = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM " + table + " WHERE account_id = ?", Long.class, accountId);
                if (count != null) {
                    total += count;
                }
            } catch (DataAccessException e) {
                log.warn("[auth] 业务写入统计跳过表 {}（{}）", table, e.getMostSpecificCause().getMessage());
            }
        }
        return total;
    }

    private Account requireAccount(long accountId) {
        Account account = accountMapper.selectById(accountId);
        if (account == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return account;
    }

    private void requireDevice(DeviceContext device) {
        if (device == null || device.getDeviceId() == null || device.getDeviceId().isBlank()) {
            throw new BusinessException(ErrorCode.AUTH_PARAM_ERROR, "缺少 X-Client-Device 请求头");
        }
    }

    private String normalizeProvider(String provider) {
        if (provider == null || provider.isBlank()) {
            throw new BusinessException(ErrorCode.AUTH_PARAM_ERROR, "provider 不能为空");
        }
        return provider.trim().toUpperCase(Locale.ROOT);
    }

    private OAuthProvider oauthProvider(String normalizedProvider) {
        return providerRegistry.getProvider(normalizedProvider.toLowerCase(Locale.ROOT));
    }

    private String requireValidPhone(String phone) {
        if (phone == null || !phone.trim().matches("^1\\d{10}$")) {
            throw new BusinessException(ErrorCode.AUTH_PHONE_INVALID);
        }
        return phone.trim();
    }

    private String providerLabel(String provider) {
        return switch (provider) {
            case "GITHUB" -> "GitHub";
            case "GOOGLE" -> "Google";
            default -> provider.charAt(0) + provider.substring(1).toLowerCase(Locale.ROOT);
        };
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    private String maskProviderUserId(String providerUserId) {
        if (providerUserId == null || providerUserId.length() <= 4) {
            return providerUserId;
        }
        return providerUserId.substring(0, 2) + "****"
                + providerUserId.substring(providerUserId.length() - 4);
    }
}
