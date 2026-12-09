package com.record.integration.notify;

import com.record.common.enums.WebhookType;
import com.record.common.exception.BusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("WebhookSender 单元测试")
class WebhookSenderTest {

    @Mock
    private RestTemplate restTemplate;

    @Test
    @DisplayName("飞书 payload 使用 msg_type + content.text")
    @SuppressWarnings("unchecked")
    void send_feishuPayload() {
        WebhookSender sender = new WebhookSender(restTemplate);
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenReturn(ResponseEntity.ok("ok"));

        sender.send(WebhookType.FEISHU, "https://open.feishu.cn/hook/x", "标题", "正文");

        ArgumentCaptor<HttpEntity<Map<String, Object>>> captor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).postForEntity(anyString(), captor.capture(), eq(String.class));
        Map<String, Object> body = captor.getValue().getBody();
        assertEquals("text", body.get("msg_type"));
        assertEquals("标题\n正文", ((Map<?, ?>) body.get("content")).get("text"));
    }

    @Test
    @DisplayName("钉钉/企微 payload 使用 msgtype + text.content")
    @SuppressWarnings("unchecked")
    void send_dingtalkPayload() {
        WebhookSender sender = new WebhookSender(restTemplate);
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenReturn(ResponseEntity.ok("ok"));

        sender.send(WebhookType.DINGTALK, "https://oapi.dingtalk.com/robot/send?access_token=x", "标题", "正文");

        ArgumentCaptor<HttpEntity<Map<String, Object>>> captor = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).postForEntity(anyString(), captor.capture(), eq(String.class));
        Map<String, Object> body = captor.getValue().getBody();
        assertEquals("text", body.get("msgtype"));
        assertEquals("标题\n正文", ((Map<?, ?>) body.get("text")).get("content"));
    }

    @Test
    @DisplayName("OFF 类型直接跳过，不发请求")
    void send_offType_skips() {
        WebhookSender sender = new WebhookSender(restTemplate);
        sender.send(WebhookType.OFF, "https://example.com/hook", "t", "c");
        verify(restTemplate, org.mockito.Mockito.never())
                .postForEntity(anyString(), any(HttpEntity.class), eq(String.class));
    }

    @Test
    @DisplayName("webhook 地址为空时抛 BusinessException")
    void send_blankUrl_throws() {
        WebhookSender sender = new WebhookSender(restTemplate);
        assertThrows(BusinessException.class, () -> sender.send(WebhookType.FEISHU, "  ", "t", "c"));
    }

    @Test
    @DisplayName("上游异常包装成 BusinessException")
    void send_upstreamError_throws() {
        WebhookSender sender = new WebhookSender(restTemplate);
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenThrow(new RuntimeException("connect timeout"));

        assertThrows(BusinessException.class,
                () -> sender.send(WebhookType.FEISHU, "https://open.feishu.cn/hook/x", "t", "c"));
    }
}
