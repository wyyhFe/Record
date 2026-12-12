package com.record.modules.auth.controller;

import com.record.common.context.AccountContext;
import com.record.common.config.AppProperties;
import com.record.common.enums.DevicePlatform;
import com.record.common.exception.AuthException;
import com.record.common.model.ApiResponse;
import com.record.modules.auth.model.DeviceContext;
import com.record.modules.auth.model.OAuthStateContext;
import com.record.modules.auth.model.dto.AdminLoginRequest;
import com.record.modules.auth.model.dto.ChangePasswordRequest;
import com.record.modules.auth.model.dto.PasswordForgotRequest;
import com.record.modules.auth.model.dto.PasswordResetRequest;
import com.record.modules.auth.model.dto.PhoneLoginRequest;
import com.record.modules.auth.model.dto.RefreshTokenRequest;
import com.record.modules.auth.model.dto.RegisterRequest;
import com.record.modules.auth.model.vo.AccountProfileVO;
import com.record.modules.auth.model.vo.AuthTokenVO;
import com.record.modules.auth.model.vo.DeviceVO;
import com.record.modules.auth.model.vo.ForgotOptionVO;
import com.record.modules.auth.model.vo.IdentityVO;
import com.record.modules.auth.model.vo.OAuthAuthorizeUrlVO;
import com.record.modules.auth.service.AuthService;
import com.record.modules.auth.service.OAuthStateService;
import com.record.modules.auth.web.DeviceContextResolver;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * 认证接口。
 *
 * <p>端×入口：web = 手机号+密码（主）+ OAuth（GitHub/Google）+ 找回密码；
 * admin = 用户名+密码；android 复用 phone-login。</p>
 *
 * <p>多端会话：登录/注册/刷新走 X-Client-Device 维度；refresh/logout 必带设备头。</p>
 */
@Slf4j
@Tag(name = "认证")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final OAuthStateService oAuthStateService;
    private final DeviceContextResolver deviceContextResolver;
    private final AppProperties appProperties;

    // =====================================================================
    // 注册 / 登录 / 会话
    // =====================================================================

    @Operation(summary = "手机号注册（注册即登录，默认 user 角色）")
    @PostMapping("/register")
    public ApiResponse<AuthTokenVO> register(@RequestBody RegisterRequest request, HttpServletRequest httpRequest) {
        return ApiResponse.success(authService.register(request, deviceContextResolver.resolve(httpRequest)));
    }

    @Operation(summary = "手机号 + 密码登录（H5 主入口，安卓/桌面共用）")
    @PostMapping("/phone-login")
    public ApiResponse<AuthTokenVO> phoneLogin(@RequestBody PhoneLoginRequest request, HttpServletRequest httpRequest) {
        return ApiResponse.success(authService.phoneLogin(request, deviceContextResolver.resolve(httpRequest)));
    }

    @Operation(summary = "用户名 + 密码登录（管理后台）")
    @PostMapping("/login")
    public ApiResponse<AuthTokenVO> adminLogin(@RequestBody AdminLoginRequest request, HttpServletRequest httpRequest) {
        return ApiResponse.success(authService.adminLogin(request, deviceContextResolver.resolve(httpRequest)));
    }

    @Operation(summary = "刷新 accessToken（refreshToken 轮换）")
    @PostMapping("/refresh")
    public ApiResponse<AuthTokenVO> refresh(@RequestBody RefreshTokenRequest request, HttpServletRequest httpRequest) {
        return ApiResponse.success(authService.refresh(request, deviceContextResolver.resolve(httpRequest)));
    }

    @Operation(summary = "退出当前设备会话")
    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest httpRequest) {
        authService.logout(AccountContext.getAccountId(), deviceContextResolver.resolve(httpRequest));
        return ApiResponse.success();
    }

    @Operation(summary = "当前账号资料（含手机号脱敏 / 绑定列表 / 是否有密码）")
    @GetMapping("/me")
    public ApiResponse<AccountProfileVO> me() {
        return ApiResponse.success(authService.me(AccountContext.getAccountId()));
    }

    // =====================================================================
    // 密码
    // =====================================================================

    @Operation(summary = "修改密码（OAuth-only 账号首次设置免旧密码）")
    @PutMapping("/password/change")
    public ApiResponse<Void> changePassword(@RequestBody ChangePasswordRequest request) {
        authService.changePassword(AccountContext.getAccountId(), request);
        return ApiResponse.success();
    }

    @Operation(summary = "找回密码可用的第三方身份列表（不暴露账号是否存在）")
    @PostMapping("/password/forgot-options")
    public ApiResponse<List<ForgotOptionVO>> forgotOptions(@RequestBody PasswordForgotRequest request) {
        return ApiResponse.success(authService.forgotOptions(request.getPhone()));
    }

    @Operation(summary = "发起找回密码：302 跳转第三方授权页（state 意图 = RESET_PASSWORD）")
    @PostMapping("/password/forgot")
    public void forgot(@RequestBody PasswordForgotRequest request, HttpServletResponse response) throws IOException {
        response.sendRedirect(authService.buildForgotAuthorizeUrl(request));
    }

    @Operation(summary = "使用 resetToken 重置密码（成功后踢出全部会话）")
    @PostMapping("/password/reset")
    public ApiResponse<Void> resetPassword(@RequestBody PasswordResetRequest request) {
        authService.resetPassword(request);
        return ApiResponse.success();
    }

    // =====================================================================
    // OAuth（LOGIN / BIND / RESET_PASSWORD 三意图，靠 state 区分）
    // =====================================================================

    @Operation(summary = "第三方登录授权地址（302 跳转，state 意图 = LOGIN；client=发起端 WEB/ADMIN，回调回跳对应前端）")
    @GetMapping("/{provider}/authorize")
    public void authorize(@PathVariable String provider,
                          @RequestParam(defaultValue = "WEB") String client,
                          @RequestParam(required = false) String clientDevice,
                          @RequestParam(required = false) String clientPlatform,
                          @RequestParam(required = false) String clientDeviceName,
                          HttpServletResponse response) throws IOException {
        response.sendRedirect(authService.buildLoginAuthorizeUrl(provider, client,
                clientDevice, clientPlatform, clientDeviceName));
    }

    @Operation(summary = "第三方绑定授权地址（返回 JSON 由前端自跳，state 意图 = BIND；client=ADMIN 时回调回跳管理后台）")
    @GetMapping("/{provider}/bind/authorize")
    public ApiResponse<OAuthAuthorizeUrlVO> bindAuthorize(@PathVariable String provider,
                                                          @RequestParam(defaultValue = "WEB") String client) {
        return ApiResponse.success(authService.buildBindAuthorizeUrl(provider, AccountContext.getAccountId(), client));
    }

    @Operation(summary = "OAuth 回调（按 state 意图分流：登录 / 绑定 / 找回核验，结果 302 回前端）")
    @GetMapping("/{provider}/callback")
    public void callback(@PathVariable String provider,
                         @RequestParam(required = false) String state,
                         @RequestParam(required = false) String code,
                         @RequestParam(required = false) String error,
                         @RequestParam(name = "error_description", required = false) String errorDescription,
                         HttpServletRequest request,
                         HttpServletResponse response) throws IOException {
        AppProperties.OAuth oauth = appProperties.getOauth();
        OAuthStateContext context = null;
        try {
            // state 先消费：只有拿到意图才知道失败时该回跳哪个前端页面
            context = oAuthStateService.consume(state);
            if (code == null || code.isBlank()) {
                // 用户在第三方授权页点了取消，provider 会回 error 而不是 code
                throw new AuthException(error == null || error.isBlank()
                        ? "未返回授权码，请重新发起"
                        : "第三方授权未完成：" + (errorDescription == null ? error : errorDescription));
            }
            // 授权与回调都是浏览器跳转、带不了自定义请求头：登录意图的设备标识由 state 带回并覆盖
            DeviceContext device = applyStateDevice(deviceContextResolver.resolve(request), context);
            switch (context.getIntent()) {
                case LOGIN -> {
                    AuthTokenVO token = authService.oauthLogin(provider, code, device);
                    String query = "accessToken=" + encode(token.getAccessToken())
                            + "&refreshToken=" + encode(token.getRefreshToken())
                            + "&expiresIn=" + token.getExpiresIn()
                            + "&accountId=" + encode(String.valueOf(token.getAccountId()))
                            + "&nickname=" + encode(token.getNickname())
                            + "&roles=" + encode(token.getRoles() == null ? "" : String.join(",", token.getRoles()));
                    // 发起端是管理后台时回跳 admin 的回调页，H5 默认走 frontend-callback-url
                    String loginCallbackUrl = context.getClient() == OAuthStateContext.Client.ADMIN
                            ? oauth.getFrontendAdminCallbackUrl()
                            : oauth.getFrontendCallbackUrl();
                    response.sendRedirect(loginCallbackUrl + "?" + query);
                }
                case BIND -> {
                    authService.bindIdentity(context.getAccountId(), provider, code);
                    String query = "success=true&provider=" + encode(provider.toUpperCase());
                    // 发起端是管理后台时回跳 admin 的回调页（带 intent=bind，前端据此走绑定结果分支）
                    String bindResultUrl = context.getClient() == OAuthStateContext.Client.ADMIN
                            ? oauth.getFrontendAdminBindResultUrl() + "?intent=bind&"
                            : oauth.getFrontendBindResultUrl() + "?";
                    response.sendRedirect(bindResultUrl + query);
                }
                case RESET_PASSWORD -> {
                    String resetToken = authService.consumeForgotCallback(provider, context.getAccountId(), code);
                    String query = "resetToken=" + encode(resetToken);
                    response.sendRedirect(oauth.getFrontendResetPasswordUrl() + "?" + query);
                }
            }
        } catch (Exception e) {
            // 回调链路是浏览器跳转，失败也要落回前端页面（带错误信息），而不是返回 JSON
            log.warn("[auth] OAuth 回调处理失败 provider={} intent={}",
                    provider, context == null ? null : context.getIntent(), e);
            String message = e.getMessage() == null ? "处理失败" : e.getMessage();
            response.sendRedirect(failureRedirectUrl(oauth, context) + "?success=false&message=" + encode(message));
        }
    }

    /** 用 state 里带回的设备标识补全回调设备上下文（BIND/RESET 意图不带设备标识，保持原值）。 */
    private DeviceContext applyStateDevice(DeviceContext device, OAuthStateContext context) {
        DeviceContext merged = device == null ? DeviceContext.builder().build() : device;
        String deviceId = trimToLength(context.getDeviceId(), 64);
        if (deviceId != null) {
            merged.setDeviceId(deviceId);
        }
        String deviceName = trimToLength(context.getDeviceName(), 64);
        if (deviceName != null) {
            merged.setDeviceName(deviceName);
        }
        if (context.getPlatform() != null && !context.getPlatform().isBlank()) {
            merged.setPlatform(parsePlatform(context.getPlatform()));
        }
        return merged;
    }

    /** 查询参数可被任意构造：按 sys_device 列长截断，避免超长值写入失败。 */
    private String trimToLength(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    /** 平台名解析失败一律按 WEB 兜底，不因设备头异常阻断登录。 */
    private DevicePlatform parsePlatform(String value) {
        try {
            return DevicePlatform.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return DevicePlatform.WEB;
        }
    }

    /** 回调失败时按 state 意图回跳对应前端结果页；state 无效（拿不到意图）时按 H5 登录回调页兜底。 */
    private String failureRedirectUrl(AppProperties.OAuth oauth, OAuthStateContext context) {
        if (context == null) {
            return oauth.getFrontendCallbackUrl();
        }
        return switch (context.getIntent()) {
            case BIND -> context.getClient() == OAuthStateContext.Client.ADMIN
                    ? oauth.getFrontendAdminBindResultUrl() + "?intent=bind"
                    : oauth.getFrontendBindResultUrl();
            case RESET_PASSWORD -> oauth.getFrontendResetPasswordUrl();
            case LOGIN -> context.getClient() == OAuthStateContext.Client.ADMIN
                    ? oauth.getFrontendAdminCallbackUrl()
                    : oauth.getFrontendCallbackUrl();
        };
    }

    // =====================================================================
    // 第三方绑定管理
    // =====================================================================

    @Operation(summary = "我的第三方绑定列表（providerUserId 脱敏）")
    @GetMapping("/identities")
    public ApiResponse<List<IdentityVO>> identities() {
        return ApiResponse.success(authService.listIdentities(AccountContext.getAccountId()));
    }

    @Operation(summary = "解绑第三方身份（至少保留一种可登录方式）")
    @DeleteMapping("/identities/{provider}")
    public ApiResponse<Void> unbindIdentity(@PathVariable String provider) {
        authService.unbindIdentity(AccountContext.getAccountId(), provider);
        return ApiResponse.success();
    }

    // =====================================================================
    // 设备管理
    // =====================================================================

    @Operation(summary = "我的登录设备列表（当前设备标记 current）")
    @GetMapping("/devices")
    public ApiResponse<List<DeviceVO>> devices(HttpServletRequest request) {
        return ApiResponse.success(authService.listDevices(AccountContext.getAccountId(),
                deviceContextResolver.resolve(request)));
    }

    @Operation(summary = "清理历史未知设备（早期每次登录新建的无设备名记录，保留当前设备）")
    @DeleteMapping("/devices/unknown")
    public ApiResponse<Integer> cleanUnknownDevices(HttpServletRequest request) {
        return ApiResponse.success(authService.cleanUnknownDevices(
                AccountContext.getAccountId(), deviceContextResolver.resolve(request)));
    }

    @Operation(summary = "移除登录设备（踢下线；不能移除当前设备）")
    @DeleteMapping("/devices/{id}")
    public ApiResponse<Void> removeDevice(@PathVariable Long id, HttpServletRequest request) {
        authService.removeDevice(AccountContext.getAccountId(), id, deviceContextResolver.resolve(request));
        return ApiResponse.success();
    }

    private String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
