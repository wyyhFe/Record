package com.record.common.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * 应用业务配置。
 * 统一管理 JWT、OAuth、地图、文件上传参数。
 */
@Data
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private Security security = new Security();
    private OAuth oauth = new OAuth();
    private Map map = new Map();
    private File file = new File();

    @Data
    public static class Security {
        private Jwt jwt = new Jwt();

        /**
         * 启动时确保存在的管理员账号用户名（sys_credential credential_type=USERNAME）。
         * 新库首个 admin 的"鸡生蛋"解法：AdminBootstrap 启动时按此配置创建/补全管理员并挂 admin 角色（幂等）。
         */
        private String bootstrapAdminUsername = "admin";

        /** 启动引导管理员初始密码（明文仅用于首启 BCrypt 入库，请登录后立即修改）。 */
        private String bootstrapAdminPassword = "admin123456";

        /**
         * 系统管理员手机号（sys_credential credential_type=PHONE）。
         * 启动时把持有该手机号的账号提权为 is_admin=1；留空则不做提权。
         * 与 bootstrap-admin-username 二选一：手机号存在时优先生效。
         */
        private String adminPhone;

        @Data
        public static class Jwt {
            /** JWT 签发者。 */
            private String issuer;

            /** JWT 密钥。 */
            private String secret;

            /** accessToken 有效期，单位分钟。 */
            private long accessTokenExpireMinutes;

            /** refreshToken 有效期，单位天。 */
            private long refreshTokenExpireDays;
        }
    }

    @Data
    public static class Map {
        /** 地图服务提供商。 */
        private String provider;

        /** 腾讯地图 Key。 */
        private String apiKey;

        /** 逆地理编码接口地址。 */
        private String reverseGeocodeUrl;

        /** 天气查询接口地址（腾讯位置服务，与逆地理共用同一个 key）。 */
        private String weatherUrl;
    }

    @Data
    public static class File {
        /** 文件大小上限，单位 MB。 */
        private long maxSizeMb;

        /** 允许上传的图片后缀。 */
        private List<String> allowedImageSuffixes = new ArrayList<>();

        /** 允许上传的视频后缀。 */
        private List<String> allowedVideoSuffixes = new ArrayList<>();

        /** 允许保存的对象存储路径前缀。 */
        private List<String> allowedPathPrefixes = new ArrayList<>();
    }

    @Data
    public static class OAuth {
        /** 登录完成后跳回前端的地址（H5 用户端）。 */
        private String frontendCallbackUrl = "http://localhost:13000/auth/callback";
        /** 登录完成后跳回前端的地址（管理后台，client=ADMIN 时回跳）。 */
        private String frontendAdminCallbackUrl = "http://localhost:18848/#/auth/callback";

        /** 管理后台发起的第三方绑定回调落点（带 intent=bind，前端在回调页展示绑定结果）。 */
        private String frontendAdminBindResultUrl = "http://localhost:18848/#/auth/callback";
        /** 绑定第三方账号完成后跳回前端的地址（区别于登录回调）。 */
        private String frontendBindResultUrl = "http://localhost:13000/account/identities";
        /** 找回密码 OAuth 核验通过后跳回前端的地址（resetToken 通过 query 下发）。 */
        private String frontendResetPasswordUrl = "http://localhost:13000/auth/reset-password";
        private Github github = new Github();
        private Google google = new Google();

        @Data
        public static class Github {
            private String clientId;
            private String clientSecret;
            private String redirectUri;
            /** token 交换端点（默认官方；国内服务器可经 CF Worker 反代）。 */
            private String tokenUrl = "https://github.com/login/oauth/access_token";
            /** 用户信息端点（默认官方；国内服务器可经 CF Worker 反代）。 */
            private String userUrl = "https://api.github.com/user";
        }

        @Data
        public static class Google {
            private String clientId;
            private String clientSecret;
            private String redirectUri;
        }
    }
}
