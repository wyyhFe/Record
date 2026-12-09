package com.record.modules.weather.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.record.common.constant.RedisKeyConstants;
import com.record.common.exception.LocationException;
import com.record.integration.map.WeatherClient;
import com.record.integration.map.WeatherResponse;
import com.record.modules.weather.model.vo.WeatherVO;
import com.record.modules.weather.service.WeatherService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 天气服务实现：adcode → 腾讯天气 → 按 adcode 缓存 30 分钟。
 * <p>adcode 由调用方（前端）从 /locations/reverse-geocode 的响应里带回，
 * 这样一次定位只打一次逆地理 + 一次天气，避免重复消耗腾讯位置服务额度。</p>
 */
@Service
public class WeatherServiceImpl implements WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherServiceImpl.class);

    /** 天气缓存时长：30 分钟（天气实况更新频率为小时级，30 分钟足够新鲜）。 */
    private static final long CACHE_TTL_MINUTES = 30;

    private final WeatherClient weatherClient;
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;

    public WeatherServiceImpl(WeatherClient weatherClient,
                              StringRedisTemplate stringRedisTemplate,
                              ObjectMapper objectMapper) {
        this.weatherClient = weatherClient;
        this.stringRedisTemplate = stringRedisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public WeatherVO current(String adcode) {
        if (adcode == null || adcode.isBlank()) {
            throw new LocationException("缺少行政区划代码，无法查询天气");
        }

        String cacheKey = RedisKeyConstants.WEATHER_NOW + adcode;
        WeatherVO cached = readCache(cacheKey);
        if (cached != null) {
            return cached;
        }

        WeatherResponse response = weatherClient.fetchNow(adcode);
        WeatherVO vo = toVO(response, adcode);
        writeCache(cacheKey, vo);
        return vo;
    }

    /**
     * 双形态防御式解析：腾讯天气的 infos 可能是
     * {@code [{infotype:1, value:"晴"}, ...]} 数组，也可能是 {@code {weather:"晴", ...}} 对象。
     * 两种都试，都不命中则返回空 VO（前端据此不自动填充，不影响写日记）。
     */
    private WeatherVO toVO(WeatherResponse response, String adcode) {
        JsonNode result = response.result();
        JsonNode realtime = result == null ? null : result.path("realtime");
        JsonNode node = realtime != null && realtime.isArray() && !realtime.isEmpty()
                ? realtime.get(0)
                : null;
        if (node == null) {
            log.warn("天气接口返回 realtime 为空, adcode={}", adcode);
            return WeatherVO.builder().adcode(adcode).build();
        }

        JsonNode infos = node.path("infos");
        String text;
        String temperature;
        String humidity;
        String windDirection;
        String windPower;

        if (infos.isArray()) {
            text = infoValue(infos, WeatherResponse.INFOTYPE_WEATHER);
            temperature = infoValue(infos, WeatherResponse.INFOTYPE_TEMPERATURE);
            windDirection = infoValue(infos, WeatherResponse.INFOTYPE_WIND_DIRECTION);
            windPower = infoValue(infos, WeatherResponse.INFOTYPE_WIND_POWER);
            humidity = infoValue(infos, WeatherResponse.INFOTYPE_HUMIDITY);
        } else {
            text = textOrNull(infos, "weather");
            temperature = textOrNull(infos, "temperature");
            windDirection = textOrNull(infos, "wind_direction");
            windPower = textOrNull(infos, "wind_power");
            humidity = textOrNull(infos, "humidity");
        }

        return WeatherVO.builder()
                .text(text)
                .temperature(parseIntOrNull(temperature))
                .humidity(parseIntOrNull(humidity))
                .wind(joinWind(windDirection, windPower))
                .adcode(adcode)
                .build();
    }

    /** 从 [{infotype, value}] 数组里取指定类型的值；取不到返回 null。 */
    private String infoValue(JsonNode infos, int infoType) {
        for (JsonNode info : infos) {
            if (info.path("infotype").asInt(-1) == infoType) {
                return textOrNull(info, "value");
            }
        }
        return null;
    }

    private String textOrNull(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return text.isBlank() ? null : text;
    }

    private Integer parseIntOrNull(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            // 腾讯偶尔返回 "26℃" 之类带单位的字符串，去掉非数字后重试
            String digits = value.replaceAll("[^0-9-]", "");
            return digits.isEmpty() ? null : Integer.valueOf(digits);
        }
    }

    private String joinWind(String direction, String power) {
        if (direction == null) {
            return power;
        }
        if (power == null) {
            return direction;
        }
        return direction + " " + power;
    }

    private WeatherVO readCache(String key) {
        try {
            String json = stringRedisTemplate.opsForValue().get(key);
            return json == null ? null : objectMapper.readValue(json, WeatherVO.class);
        } catch (JsonProcessingException | RuntimeException e) {
            // 缓存损坏/Redis 不可用都只当未命中，不影响主链路
            log.warn("天气缓存读取失败, key={}, cause={}", key, e.getMessage());
            return null;
        }
    }

    private void writeCache(String key, WeatherVO vo) {
        try {
            stringRedisTemplate.opsForValue()
                    .set(key, objectMapper.writeValueAsString(vo), CACHE_TTL_MINUTES, TimeUnit.MINUTES);
        } catch (JsonProcessingException | RuntimeException e) {
            log.warn("天气缓存写入失败, key={}, cause={}", key, e.getMessage());
        }
    }
}
