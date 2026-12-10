package com.record.common.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * 缓存请求体和响应体的过滤器。
 * <p>用 {@link ContentCachingRequestWrapper} 和 {@link ContentCachingResponseWrapper}
 * 在最前置位置包裹，使切面在请求处理完毕后仍能读取请求体和响应体内容用于日志。</p>
 * <p>同时为每个请求生成 trace ID（{@code rid}）写入 MDC，
 * 后续所有日志（业务日志、SQL 日志等）都会带上该 ID，实现全链路追踪。</p>
 * <p>注意：{@code ContentCachingResponseWrapper} 不会自动将缓存内容写回原始响应，
 * 必须在 {@code chain.doFilter()} 之后调用 {@code copyBodyToResponse()}。</p>
 * <p><b>流式（SSE）接口例外：</b>SSE/Flux 接口在异步阶段才向响应写出事件，
 * 而 {@code ContentCachingResponseWrapper} 只把内容缓存在内存、且只会在本次
 * {@code doFilter} 返回时回写一次 —— 初始分发返回时流还没有数据，异步阶段写出的事件
 * 全部滞留在缓存里永远到不了客户端，表现为“连上即断开、收不到任何事件”。
 * 因此流式接口只包裹请求体（请求体在初始分发阶段同步读完，安全），响应必须直通。</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CachingRequestResponseFilter extends OncePerRequestFilter {

    /**
     * 流式（SSE/Flux）接口路径后缀，这些接口的响应不能缓存。
     * <p>新增流式接口时必须同步加入本列表，否则 SSE 事件会被响应缓存吞掉。</p>
     */
    private static final List<String> STREAMING_PATH_SUFFIXES = List.of(
            "/ai/chat/stream",
            "/ai/rewrite/stream",
            "/notifications/stream"
    );

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        // 生成全链路追踪 ID（16 位十六进制，无横线）
        String rid = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        MDC.put("rid", rid);
        try {
            if (isStreamingRequest(request)) {
                // 流式接口：请求体仍缓存（供切面打印请求日志），响应直通
                chain.doFilter(new ContentCachingRequestWrapper(request), response);
                return;
            }
            ContentCachingRequestWrapper requestWrapper = new ContentCachingRequestWrapper(request);
            ContentCachingResponseWrapper responseWrapper = new ContentCachingResponseWrapper(response);
            try {
                chain.doFilter(requestWrapper, responseWrapper);
            } finally {
                responseWrapper.copyBodyToResponse();
            }
        } finally {
            MDC.remove("rid");
        }
    }

    /**
     * 是否为流式请求：Accept 明确声明 text/event-stream，或命中已登记的流式接口路径。
     */
    private boolean isStreamingRequest(HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        if (accept != null && accept.contains(MediaType.TEXT_EVENT_STREAM_VALUE)) {
            return true;
        }
        String uri = request.getRequestURI();
        for (String suffix : STREAMING_PATH_SUFFIXES) {
            if (uri.endsWith(suffix)) {
                return true;
            }
        }
        return false;
    }
}
