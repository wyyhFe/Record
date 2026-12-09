package com.record.modules.weather.service;

import com.record.modules.weather.model.vo.WeatherVO;

/**
 * 天气服务接口。
 */
public interface WeatherService {

    /**
     * 按行政区划 adcode 查当前天气实况（结果按 adcode 缓存 30 分钟）。
     * 上游失败时抛 LocationException，由调用方决定是否降级。
     */
    WeatherVO current(String adcode);
}
