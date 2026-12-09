package com.record.integration.notify;

import com.record.common.enums.WebhookType;
import com.record.common.exception.BusinessException;
import com.record.common.exception.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * IM 机器人 webhook 发送器。
 * <p>各平台入参格式不同，统一在这里收口：</p>
 * <ul>
 *   <li>飞书：{@code {"msg_type":"text","content":{"text":"..."}}}</li>
 *   <li>钉钉 / 企业微信：{@code {"msgtype":"text","text":{"content":"..."}}}</li>
 *   <li>自定义：{@code {"title":"...","content":"..."}}</li>
 * </ul>
 * <p>注意：webhook URL 自带 token，属敏感信息，日志里只打域名 + 类型，不打印完整 URL。</p>
 */
@Component
public class WebhookSender {

    private static final Logger log = LoggerFactory.getLogger(WebhookSender.class);

    private final RestTemplate restTemplate;

    public WebhookSender(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * 发送一条文本消息。
     * @throws BusinessException 网络异常或对方返回非 2xx
     */
    public void send(WebhookType type, String webhookUrl, String title, String content) {
        if (type == null || type == WebhookType.OFF) {
            return;
        }
        if (webhookUrl == null || webhookUrl.isBlank()) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "未配置 webhook 地址");
        }

        Map<String, Object> payload = buildPayload(type, title, content);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        try {
            ResponseEntity<String> response = restTemplate.postForEntity(
                    webhookUrl, new HttpEntity<>(payload, headers), String.class);
            if (!response.getStatusCode().is2xxSuccessful()) {
                throw new BusinessException(ErrorCode.SYSTEM_ERROR,
                        "webhook 返回 " + response.getStatusCode().value());
            }
            log.info("[webhook] 发送成功 type={} host={}", type, hostOf(webhookUrl));
        } catch (BusinessException e) {
            throw e;
        } catch (RuntimeException e) {
            log.warn("[webhook] 发送失败 type={} host={} cause={}", type, hostOf(webhookUrl), e.getMessage());
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "webhook 发送失败: " + e.getMessage());
        }
    }

    /**
     * 按平台组装请求体。飞书/钉钉/企微的 text 字段都是纯文本，
     * 把标题和正文用换行拼在一起（各平台不支持 markdown 标题）。
     */
    private Map<String, Object> buildPayload(WebhookType type, String title, String content) {
        String text = (title == null || title.isBlank()) ? content : title + "\n" + content;
        return switch (type) {
            case FEISHU -> Map.of(
                    "msg_type", "text",
                    "content", Map.of("text", text));
            case DINGTALK, WECOM -> Map.of(
                    "msgtype", "text",
                    "text", Map.of("content", text));
            case CUSTOM -> {
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("title", title == null ? "" : title);
                payload.put("content", content == null ? "" : content);
                yield payload;
            }
            case OFF -> Map.of();
        };
    }

    /** 只取 URL 的 host 打日志，避免 token 泄漏。 */
    private String hostOf(String url) {
        try {
            return java.net.URI.create(url).getHost();
        } catch (RuntimeException e) {
            return "(invalid-url)";
        }
    }
}
