package com.record.common.config;

import com.record.common.enums.CodeEnum;
import com.record.internal.InternalTokenInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.core.convert.converter.ConverterFactory;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 统一枚举标准（D17）：查询参数（GET /api/...?status=1）按 int code 绑定枚举，
 * 与 JSON body（@JsonCreator fromCode）、DB 存储（@EnumValue）共用同一份取值。
 *
 * <p>同时注册服务间内部接口鉴权拦截器（/internal/** 用 X-Internal-Token，绕过用户 JWT）。</p>
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    private final InternalTokenInterceptor internalTokenInterceptor;

    public WebMvcConfig(InternalTokenInterceptor internalTokenInterceptor) {
        this.internalTokenInterceptor = internalTokenInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(internalTokenInterceptor).addPathPatterns("/internal/**");
    }

    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverterFactory(new CodeEnumConverterFactory());
    }

    /**
     * 字符串 → CodeEnum：按 code 匹配；非数字或未知 code 抛 IllegalArgumentException（Spring 转 400）。
     */
    static class CodeEnumConverterFactory implements ConverterFactory<String, CodeEnum> {

        @Override
        public <T extends CodeEnum> Converter<String, T> getConverter(Class<T> targetType) {
            return source -> {
                int code;
                try {
                    code = Integer.parseInt(source.trim());
                } catch (NumberFormatException ex) {
                    throw new IllegalArgumentException(
                            "Invalid " + targetType.getSimpleName() + " code: " + source, ex);
                }
                for (T constant : targetType.getEnumConstants()) {
                    if (constant.getCode() == code) {
                        return constant;
                    }
                }
                throw new IllegalArgumentException(
                        "Unknown " + targetType.getSimpleName() + " code: " + code);
            };
        }
    }
}
