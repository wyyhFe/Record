package com.record.security.filter;

import com.record.common.context.AccountContext;
import com.record.modules.auth.mapper.AccountMapper;
import com.record.modules.auth.model.entity.Account;
import com.record.security.service.JwtTokenProvider;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * JWT 认证过滤器（账号模型 v2）。
 *
 * <p>与旧实现的差异（D2 多端会话）：业务请求只验 JWT 签名与过期，不再逐请求查 Redis 会话；
 * 会话有效性（sid + refreshToken 轮换）只在 refresh / logout 时由 SessionService 校验。
 * refreshToken 打到业务端点时不建立认证（视为未登录）。</p>
 *
 * <p>认证主体为 accountId（Long），权限来自 sys_account.is_admin：
 * 1=ROLE_admin（系统管理员，全菜单），0=ROLE_user（普通用户，按 sys_account_menu 分配菜单）。</p>
 */
@Slf4j
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final SimpleGrantedAuthority AUTHORITY_ADMIN = new SimpleGrantedAuthority("ROLE_admin");
    private static final SimpleGrantedAuthority AUTHORITY_USER = new SimpleGrantedAuthority("ROLE_user");

    /**
     * 允许用 {@code ?token=} 传递 accessToken 的路径。
     * 只开给 SSE 长连接：浏览器 EventSource 无法设置 Authorization 头，
     * 不给例外就只能让推送接口匿名。查询串会进访问日志，所以不要扩大到普通接口。
     */
    private static final String[] QUERY_TOKEN_PATHS = {
            "/notifications/stream"
    };

    private final JwtTokenProvider jwtTokenProvider;
    private final AccountMapper accountMapper;

    public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider, AccountMapper accountMapper) {
        this.jwtTokenProvider = jwtTokenProvider;
        this.accountMapper = accountMapper;
    }

    /**
     * 关键：返回 Flux/SSE 的接口会触发 Spring MVC 的异步二次分发（async dispatch）。
     * 默认 OncePerRequestFilter 会跳过异步分发，导致二次进入过滤器链时 SecurityContext 为空，
     * AuthorizationFilter 误判为未登录返回 401（即使初始分发已认证成功）。
     * 这里让 JWT 过滤器也在异步分发时执行，重新解析并填充认证上下文。
     */
    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            String token = resolveToken(request);
            if (StringUtils.hasText(token)) {
                JwtTokenProvider.JwtPayload payload = null;
                try {
                    payload = jwtTokenProvider.parse(token);
                } catch (Exception e) {
                    // 无效 token：不建立认证，由 SecurityConfig 的 entryPoint 返回 401
                    log.debug("[auth] JWT 解析失败：{}", e.getMessage());
                }
                if (payload != null && payload.isAccess()) {
                    AccountContext.set(payload.getAccountId(), payload.getDeviceId(), payload.getSessionId());
                    Account account = accountMapper.selectById(payload.getAccountId());
                    boolean admin = account != null && Boolean.TRUE.equals(account.getIsAdmin());
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(payload.getAccountId(), null,
                                    List.of(admin ? AUTHORITY_ADMIN : AUTHORITY_USER));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
            chain.doFilter(request, response);
        } finally {
            AccountContext.clear();
            SecurityContextHolder.clearContext();
        }
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (StringUtils.hasText(header) && header.startsWith(BEARER_PREFIX)) {
            return header.substring(BEARER_PREFIX.length()).trim();
        }
        for (String path : QUERY_TOKEN_PATHS) {
            if (request.getRequestURI().endsWith(path)) {
                String queryToken = request.getParameter("token");
                if (StringUtils.hasText(queryToken)) {
                    return queryToken.trim();
                }
                break;
            }
        }
        return null;
    }
}
