package com.record.security.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.record.common.exception.ErrorCode;
import com.record.common.model.ApiResponse;
import com.record.security.filter.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Spring Security 配置（账号模型 v2）。
 *
 * <p>放行清单与 02-认证契约.md 对齐：登录/注册/刷新/OAuth 授权与回调/找回密码全链路匿名，
 * 其余一律 authenticated；管理端 /system/** 仍要求 admin 角色。</p>
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ObjectMapper objectMapper;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PERMIT_ALL).permitAll()
                        // 文章：公开只读（列表/详情/评论列表）；发评论/点赞/写需登录，由 Service 校验可见性
                        .requestMatchers(HttpMethod.GET, "/articles", "/articles/**").permitAll()
                        // 系统管理（菜单/用户/站点配置维护）仅系统管理员可用
                        .requestMatchers("/system/**").hasRole("admin")
                        // 管理台数据面：管理员与普通用户都可进入（普通用户按分配的菜单使用，
                        // 服务端各 Service 再按 accountId + is_admin 控制数据范围）
                        .requestMatchers("/admin/**", "/dashboard/**").hasAnyRole("admin", "user")
                        .anyRequest().authenticated())
                .exceptionHandling(handler -> handler.authenticationEntryPoint((request, response, e) -> {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType("application/json;charset=UTF-8");
                    response.getOutputStream().write(
                            objectMapper.writeValueAsBytes(ApiResponse.failure(ErrorCode.UNAUTHORIZED.getCode(), ErrorCode.UNAUTHORIZED.getMessage())));
                }))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /** 匿名放行清单（02-认证契约.md §3/§6）；含接口文档（Knife4j /doc.html 与 /webjars/** 静态资源）与健康检查 /actuator/health/**（部署探活用）。 */
    private static final String[] PERMIT_ALL = {
            "/auth/login",
            "/auth/register",
            "/auth/phone-login",
            "/auth/refresh",
            "/auth/*/authorize",
            "/auth/*/callback",
            "/auth/password/forgot-options",
            "/auth/password/forgot",
            "/auth/password/reset",
            "/system/menu/get-async-routes",
            // 公开日记：访客只读列表 + 单篇详情（只返回 visibility=PUBLIC 的内容）
            "/diaries/public-detail/**",
            "/diaries/hall",
            // 站点配置：页脚/站点名等公开文案，访客与登录页都要读
            "/config/public",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/doc.html",
            "/webjars/**",
            "/swagger-resources/**",
            "/error",
            "/actuator/health/**",
            // 服务间内部只读接口：绕过用户 JWT，改由 InternalTokenInterceptor 用 X-Internal-Token 守护
            "/internal/**"
    };

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        // H5（localhost:13000）与管理后台（18848）跨域；生产由 nginx 同源反代，不再依赖 CORS。
        // 反代/多域名部署时可通过 CORS_ALLOWED_ORIGIN_PATTERNS 注入额外来源（逗号分隔，
        // 如 https://recordlife.top），否则跨域请求会被 Spring Security 的 CORS 过滤器以 403 拒绝。
        // Capacitor Android 壳（server.androidScheme=https）的 WebView origin 是 https://localhost，
        // 同样需要放行；capacitor://localhost 为 iOS 壳的惯用 origin，一并预留。
        List<String> originPatterns = new ArrayList<>(
                List.of("http://localhost:*", "http://127.0.0.1:*", "https://localhost", "capacitor://localhost"));
        String extra = System.getenv("CORS_ALLOWED_ORIGIN_PATTERNS");
        if (extra != null && !extra.isBlank()) {
            for (String pattern : extra.split(",")) {
                if (!pattern.isBlank()) {
                    originPatterns.add(pattern.trim());
                }
            }
        }
        config.setAllowedOriginPatterns(originPatterns);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("Authorization", "Content-Disposition"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
