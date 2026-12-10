package com.record.modules.system.model.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 匿名可读的站点配置快照。
 *
 * <p>{@code version} 取配置最后更新时间（epoch 毫秒），前端轮询时先比版本，
 * 未变化就不再替换本地值。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicConfigVO {

    private long version;

    private Map<String, String> values;
}
