package com.record.common.enums;

/**
 * 统一枚举标准（D17）：所有业务枚举实现本接口，
 * 数据库（TINYINT）、API JSON（int）、查询参数（int）全链路共用同一份 code。
 * 不存在第二种表示（字符串 name 只用于 Java 代码内部引用，不出现在任何契约面）。
 */
public interface CodeEnum {

    /** 全链路唯一取值标识。 */
    int getCode();
}
