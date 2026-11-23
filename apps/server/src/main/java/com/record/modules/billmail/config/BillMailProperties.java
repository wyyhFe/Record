package com.record.modules.billmail.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 账单邮箱监听配置（app.bill-mail）。
 * 监听逻辑：IMAP SSL 轮询 → robot@xiaomi.com 来信 zip 附件 → 落待导入记录。
 */
@Data
@ConfigurationProperties(prefix = "app.bill-mail")
public class BillMailProperties {

    /** 总开关：false 时不启动轮询任务、不响应手动检查 */
    private boolean enabled = true;

    /** IMAP 轮询间隔（毫秒） */
    private long pollIntervalMs = 300_000L;

    /** 启动后首次轮询延迟（毫秒），给数据库/连接池留预热时间 */
    private long initialDelayMs = 30_000L;

    /** zip 附件落盘根目录 */
    private String storageDir = "./data/bill-mail";

    /** zip 附件最大体积（MB），超过直接拒绝 */
    private int maxZipMb = 50;

    /** 发件人过滤包含串（不区分大小写） */
    private String fromFilter = "robot@xiaomi.com";

    /** QQ 邮箱 IMAP 服务器 */
    private String imapHost = "imap.qq.com";

    /** IMAP 端口（SSL） */
    private int imapPort = 993;

    /** 单次轮询每账号最多处理邮件数 */
    private int fetchLimit = 10;

    /** 已终态（IMPORTED/FAILED/DISMISSED）记录的 zip 文件保留天数，超期清理 */
    private int retentionDays = 30;
}
