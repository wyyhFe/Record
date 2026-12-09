package com.record.modules.weather.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.record.integration.map.WeatherClient;
import com.record.integration.map.WeatherResponse;
import com.record.modules.weather.model.vo.WeatherVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("WeatherServiceImpl 单元测试")
class WeatherServiceImplTest {

    @Mock
    private WeatherClient weatherClient;
    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private WeatherServiceImpl weatherService;

    @BeforeEach
    void setUp() {
        weatherService = new WeatherServiceImpl(weatherClient, stringRedisTemplate, objectMapper);
    }

    private WeatherResponse responseOf(String json) throws Exception {
        JsonNode result = objectMapper.readTree(json).path("result");
        return new WeatherResponse(0, "OK", result);
    }

    @Test
    @DisplayName("infos 为数组形态时正确解析天气/温度/风/湿度")
    void current_parsesArrayInfos() throws Exception {
        WeatherResponse response = responseOf("""
                {"result": {"realtime": [{"adcode": "440305", "infos": [
                  {"infotype": 1, "value": "小雨"},
                  {"infotype": 2, "value": "26"},
                  {"infotype": 3, "value": "东风"},
                  {"infotype": 4, "value": "<3级"},
                  {"infotype": 5, "value": "45"}
                ]}]}}
                """);
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn(null);
        when(weatherClient.fetchNow("440305")).thenReturn(response);

        WeatherVO vo = weatherService.current("440305");

        assertEquals("小雨", vo.getText());
        assertEquals(26, vo.getTemperature());
        assertEquals(45, vo.getHumidity());
        assertEquals("东风 <3级", vo.getWind());
        assertEquals("440305", vo.getAdcode());
    }

    @Test
    @DisplayName("infos 为对象形态时同样能解析（防御式双形态）")
    void current_parsesObjectInfos() throws Exception {
        WeatherResponse response = responseOf("""
                {"result": {"realtime": [{"adcode": "440305", "infos": {
                  "weather": "多云", "temperature": "30", "humidity": "60",
                  "wind_direction": "南风", "wind_power": "4级"
                }}]}}
                """);
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn(null);
        when(weatherClient.fetchNow("440305")).thenReturn(response);

        WeatherVO vo = weatherService.current("440305");

        assertEquals("多云", vo.getText());
        assertEquals(30, vo.getTemperature());
        assertEquals("南风 4级", vo.getWind());
    }

    @Test
    @DisplayName("realtime 为空时返回仅含 adcode 的空 VO，不抛异常")
    void current_emptyRealtime_returnsAdcodeOnly() throws Exception {
        WeatherResponse response = responseOf("{\"result\": {\"realtime\": []}}");
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get(anyString())).thenReturn(null);
        when(weatherClient.fetchNow("440305")).thenReturn(response);

        WeatherVO vo = weatherService.current("440305");

        assertNull(vo.getText());
        assertEquals("440305", vo.getAdcode());
    }

    @Test
    @DisplayName("adcode 为空时抛 LocationException")
    void current_blankAdcode_throws() {
        org.junit.jupiter.api.Assertions.assertThrows(
                com.record.common.exception.LocationException.class,
                () -> weatherService.current(" "));
    }
}
