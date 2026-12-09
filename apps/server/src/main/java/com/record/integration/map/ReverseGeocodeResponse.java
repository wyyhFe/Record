package com.record.integration.map;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * 腾讯地图逆地理编码响应（/ws/geocoder/v1）。
 * <p>返回结构：{@code {status, message, result: {address, address_component, ad_info}}}；
 * adcode（行政区划代码）在 {@code result.ad_info.adcode}，天气查询按它入参。</p>
 */
@Data
public class ReverseGeocodeResponse {
    private Integer status;
    private String message;
    private Result result;

    @Data
    public static class Result {
        private String address;
        @JsonProperty("address_component")
        private AddressComponent addressComponent;
        @JsonProperty("ad_info")
        private AdInfo adInfo;
    }

    @Data
    public static class AddressComponent {
        private String province;
        private String city;
        private String district;
    }

    @Data
    public static class AdInfo {
        /** 行政区划代码（如 440305），天气查询的入参。 */
        private String adcode;
    }
}
