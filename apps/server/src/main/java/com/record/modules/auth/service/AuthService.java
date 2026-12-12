package com.record.modules.auth.service;

import com.record.modules.auth.model.DeviceContext;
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

import java.util.List;

/**
 * 认证服务（02-认证契约.md 为唯一契约源）。
 */
public interface AuthService {

    /** H5 注册（手机号+密码），成功即登录（D6：默认角色 user，无管理员提权）。 */
    AuthTokenVO register(RegisterRequest request, DeviceContext device);

    /** 手机号 + 密码登录（web/android 主入口）。 */
    AuthTokenVO phoneLogin(PhoneLoginRequest request, DeviceContext device);

    /** 管理后台用户名 + 密码登录。 */
    AuthTokenVO adminLogin(AdminLoginRequest request, DeviceContext device);

    /** 刷新令牌（轮换 refreshToken；X-Client-Device 必带）。 */
    AuthTokenVO refresh(RefreshTokenRequest request, DeviceContext device);

    /** 登出（X-Client-Device 必带）。 */
    void logout(Long accountId, DeviceContext device);

    /** 当前账号资料（含手机号脱敏 + 绑定列表）。 */
    AccountProfileVO me(Long accountId);

    /** 修改密码；OAuth-only 账号首次设置密码时 oldPassword 为空跳过旧密码校验。 */
    void changePassword(Long accountId, ChangePasswordRequest request);

    /** 找回密码：可用的第三方校验方式（不暴露账号是否存在）。 */
    List<ForgotOptionVO> forgotOptions(String phone);

    /** 找回密码：发起 OAuth 校验，返回授权跳转 URL。 */
    String buildForgotAuthorizeUrl(PasswordForgotRequest request);

    /** 找回密码：OAuth 回调核验（RESET_PASSWORD 意图），返回一次性 resetToken。 */
    String consumeForgotCallback(String provider, Long accountId, String code);

    /** 找回密码：用 resetToken 重置密码并踢出全部会话。 */
    void resetPassword(PasswordResetRequest request);

    /** 第三方绑定列表。 */
    List<IdentityVO> listIdentities(Long accountId);

    /** 解绑第三方身份（守卫：至少保留一种可登录方式）。 */
    void unbindIdentity(Long accountId, String provider);

    /** 设备列表（current 标记当前设备）。 */
    List<DeviceVO> listDevices(Long accountId, DeviceContext device);

    /** 移除设备（不可移除当前设备；同时删除其会话）。 */
    void removeDevice(Long accountId, Long deviceId, DeviceContext device);

    /**
     * 清理历史「未知设备」：早期客户端未上报设备头时，每次登录都会新建一条无设备名的记录。
     * 只删无设备名且非当前设备的行，返回删除条数。
     */
    int cleanUnknownDevices(Long accountId, DeviceContext device);

    /**
     * OAuth 登录：构建授权跳转 URL（LOGIN 意图）。
     * client=发起端（WEB/ADMIN），回调时回跳对应前端；deviceId/platform/deviceName 为发起端设备标识，
     * 因授权跳转带不了自定义请求头，需随 state 带回回调（可为 null，回调时退回后端随机生成）。
     */
    String buildLoginAuthorizeUrl(String provider, String client,
                                  String deviceId, String platform, String deviceName);

    /** OAuth 绑定：构建授权跳转 URL（BIND 意图）。 */
    OAuthAuthorizeUrlVO buildBindAuthorizeUrl(String provider, Long accountId, String client);

    /** OAuth 登录回调（LOGIN 意图；幽灵账号在此创建）。 */
    AuthTokenVO oauthLogin(String provider, String code, DeviceContext device);

    /** OAuth 绑定回调（BIND 意图；含幽灵账号自动收养，D9/D12）。 */
    void bindIdentity(Long accountId, String provider, String code);
}
