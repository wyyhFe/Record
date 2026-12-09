package com.record.modules.weather.controller;

import com.record.common.model.ApiResponse;
import com.record.modules.weather.model.vo.WeatherVO;
import com.record.modules.weather.service.WeatherService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 天气辅助接口（写日记自动填充当前天气）。
 */
@Tag(name = "天气")
@RestController
@RequestMapping("/weather")
public class WeatherController {

    private final WeatherService weatherService;

    public WeatherController(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    /**
     * 按行政区划 adcode 查当前天气（adcode 由 /locations/reverse-geocode 返回，避免重复逆地理）。
     */
    @Operation(summary = "当前天气（adcode → 天气实况）")
    @GetMapping("/current")
    public ApiResponse<WeatherVO> current(@RequestParam String adcode) {
        return ApiResponse.success(weatherService.current(adcode));
    }
}
