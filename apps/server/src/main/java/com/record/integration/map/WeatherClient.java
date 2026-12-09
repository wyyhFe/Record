package com.record.integration.map;

import com.record.common.config.AppProperties;
import com.record.common.exception.LocationException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 腾讯地图天气查询客户端（服务端调用，按 key 鉴权）。
 * <p>注意：腾讯 WebService key 默认开启 IP 白名单（status=112 来源 IP 未被授权），
 * 本地开发需在腾讯位置服务控制台把开发机出口 IP 加入白名单。接口文档：
 * https://lbs.qq.com/service/webService/webServiceGuide/weatherinfo</p>
 */
@Component
public class WeatherClient {

    private final RestTemplate restTemplate;
    private final AppProperties appProperties;

    public WeatherClient(RestTemplate restTemplate, AppProperties appProperties) {
        this.restTemplate = restTemplate;
        this.appProperties = appProperties;
    }

    public WeatherResponse fetchNow(String adcode) {
        String url = UriComponentsBuilder.fromHttpUrl(appProperties.getMap().getWeatherUrl())
                .queryParam("key", appProperties.getMap().getApiKey())
                .queryParam("adcode", adcode)
                .queryParam("type", "now")
                .toUriString();

        WeatherResponse response = restTemplate.getForObject(url, WeatherResponse.class);
        if (response == null || response.status() == null || response.status() != 0) {
            Integer status = response == null ? null : response.status();
            String message = response == null ? null : response.message();
            throw new LocationException("天气查询失败: status=" + status + ", message=" + message);
        }
        return response;
    }
}
