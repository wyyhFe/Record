package com.record.integration.map;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * 腾讯地图天气查询响应（/ws/weather/v1，type=now）。
 * <p>接口返回 {@code {status, message, result: {realtime: [ {adcode, city, infos} ]}}}。
 * <b>infos 的形态在不同版本/文档中存在两种可能</b>（数组 [{infotype,value}] 或对象
 * {weather,temperature,...}），且本地 key 为 IP 白名单制无法离线验证，
 * 故这里保留原始 {@link JsonNode}，由 service 层做双形态防御式取值。</p>
 */
public record WeatherResponse(Integer status, String message, JsonNode result) {

    /** 天气现象（如 晴/多云/小雨）的 infotype 编码。 */
    public static final int INFOTYPE_WEATHER = 1;
    /** 温度（℃）。 */
    public static final int INFOTYPE_TEMPERATURE = 2;
    /** 风向（如 东风）。 */
    public static final int INFOTYPE_WIND_DIRECTION = 3;
    /** 风力（如 3级）。 */
    public static final int INFOTYPE_WIND_POWER = 4;
    /** 湿度（%）。 */
    public static final int INFOTYPE_HUMIDITY = 5;
}
