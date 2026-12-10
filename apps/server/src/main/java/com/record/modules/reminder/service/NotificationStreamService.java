package com.record.modules.reminder.service;

import com.record.modules.reminder.model.vo.NotificationVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 站内通知 SSE 长连接注册表。
 *
 * <p>按 accountId 维护 SseEmitter 集合：同一账号开多个标签页就是多条连接，
 * 一条断开不能影响其它标签页，所以集合里的每条连接独立摘除。</p>
 *
 * <p>连接本身短暂（30 分钟上限），到期由浏览器 EventSource 自动重连；
 * 服务端不做重连补偿，只保证「断开能清理干净、不泄漏 emitter」。</p>
 */
@Slf4j
@Service
public class NotificationStreamService {

    /** 单条连接的空闲上限：30 分钟。到期 EventSource 会自己重连，无需服务端补偿。 */
    private static final long EMITTER_TIMEOUT_MS = 30 * 60 * 1000L;

    /** 心跳间隔：低于常见反向代理 60s 空闲断开阈值，防止链路被掐。 */
    private static final long HEARTBEAT_INTERVAL_MS = 25_000L;

    /** accountId → 该账号已建立的连接。 */
    private final Map<Long, Set<SseEmitter>> emitters = new ConcurrentHashMap<>();

    /**
     * 建立一条长连接并登记到账号名下。
     * 订阅成功先发一条 ready 事件，前端据此确认「推送通道可用、可以停掉轮询」。
     */
    public SseEmitter subscribe(Long accountId) {
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT_MS);
        Set<SseEmitter> bucket = emitters.computeIfAbsent(accountId, key -> ConcurrentHashMap.newKeySet());
        bucket.add(emitter);

        Runnable cleanup = () -> remove(accountId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(cleanup);
        emitter.onError(error -> cleanup.run());

        try {
            emitter.send(SseEmitter.event().name("ready").data("ok"));
        } catch (Exception ex) {
            // 连 ready 都写不出去，说明连接已经不可用，直接摘掉
            remove(accountId, emitter);
            return emitter;
        }
        log.debug("[notification-stream] account={} 已连接，当前 {} 条", accountId, bucket.size());
        return emitter;
    }

    /**
     * 把新通知推给该账号下所有在线标签页。
     * 推送失败只摘掉那一条连接 —— 通知本身已经落库，前端下次拉列表仍能看到。
     */
    public void push(Long accountId, NotificationVO notification) {
        Set<SseEmitter> bucket = emitters.get(accountId);
        if (bucket == null || bucket.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : bucket) {
            try {
                emitter.send(SseEmitter.event().name("notification").data(notification));
            } catch (Exception ex) {
                log.debug("[notification-stream] account={} 推送失败，摘除连接：{}", accountId, ex.getMessage());
                remove(accountId, emitter);
            }
        }
    }

    /** 心跳：注释帧不会进入前端 onmessage，只用来保活。 */
    @Scheduled(fixedRate = HEARTBEAT_INTERVAL_MS)
    public void heartbeat() {
        if (emitters.isEmpty()) {
            return;
        }
        emitters.forEach((accountId, bucket) -> {
            for (SseEmitter emitter : bucket) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (Exception ex) {
                    remove(accountId, emitter);
                }
            }
        });
    }

    /** 摘除单条连接；账号下没有连接了就把桶一起清掉，避免 map 无限增长。 */
    private void remove(Long accountId, SseEmitter emitter) {
        Set<SseEmitter> bucket = emitters.get(accountId);
        if (bucket == null) {
            return;
        }
        bucket.remove(emitter);
        if (bucket.isEmpty()) {
            emitters.remove(accountId);
        }
    }
}
