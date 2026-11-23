package com.record.modules.billmail.listener;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.modules.billmail.config.BillMailProperties;
import com.record.modules.billmail.model.entity.BillMailConfig;
import com.record.modules.billmail.model.entity.BillMailRecord;
import com.record.modules.billmail.mapper.BillMailConfigMapper;
import com.record.modules.billmail.mapper.BillMailRecordMapper;
import com.record.modules.ai.provider.ProviderKeyCipher;
import com.record.modules.reminder.mapper.NotificationMapper;
import com.record.modules.reminder.model.entity.Notification;
import com.record.common.enums.ReminderBusinessType;
import jakarta.mail.BodyPart;
import jakarta.mail.Flags;
import jakarta.mail.Folder;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.Store;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeUtility;
import jakarta.mail.search.AndTerm;
import jakarta.mail.search.FlagTerm;
import jakarta.mail.search.FromStringTerm;
import jakarta.mail.search.SearchTerm;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * QQ 邮箱 IMAP 轮询监听器：拉取 robot@xiaomi.com 发来的未读邮件，
 * 提取 zip 附件落盘并生成待导入记录（biz_bill_mail_record）+ 站内通知。
 * 解压/解析/入账由用户填解压码后触发（见 BillMailServiceImpl）。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.bill-mail.enabled", havingValue = "true")
public class BillMailImapListener {

    /** zip 附件名中的账单区间，如 2026.01.01-2026.11.20 */
    private static final Pattern PERIOD_PATTERN =
            Pattern.compile("(\\d{4})\\.(\\d{2})\\.(\\d{2})-(\\d{4})\\.(\\d{2})\\.(\\d{2})");

    private final BillMailProperties properties;
    private final BillMailConfigMapper configMapper;
    private final BillMailRecordMapper recordMapper;
    private final NotificationMapper notificationMapper;
    private final BillMailStorage storage;

    public BillMailImapListener(BillMailProperties properties,
                                BillMailConfigMapper configMapper,
                                BillMailRecordMapper recordMapper,
                                NotificationMapper notificationMapper,
                                BillMailStorage storage) {
        this.properties = properties;
        this.configMapper = configMapper;
        this.recordMapper = recordMapper;
        this.notificationMapper = notificationMapper;
        this.storage = storage;
    }

    /** 定时轮询所有启用的邮箱配置。 */
    @Scheduled(fixedDelayString = "${app.bill-mail.poll-interval-ms:300000}",
            initialDelayString = "${app.bill-mail.initial-delay-ms:30000}")
    public void pollAllEnabled() {
        List<BillMailConfig> configs = configMapper.selectList(
                new LambdaQueryWrapper<BillMailConfig>().eq(BillMailConfig::getEnabled, true));
        for (BillMailConfig config : configs) {
            try {
                int created = pollOne(config);
                if (created > 0) {
                    log.info("[bill-mail] 账号 {} 新增 {} 封账单邮件", config.getUserId(), created);
                }
                touch(config, null);
            } catch (Exception e) {
                log.warn("[bill-mail] 轮询邮箱 {} 失败：{}", config.getEmail(), e.getMessage());
                touch(config, describe(e));
            }
        }
        cleanupExpiredZips();
    }

    /** 手动触发：立即轮询指定用户配置，返回新记录数。 */
    public int pollForUser(BillMailConfig config) {
        int created;
        try {
            created = pollOne(config);
            touch(config, null);
        } catch (Exception e) {
            touch(config, describe(e));
            throw new IllegalStateException("邮箱连接失败：" + e.getMessage(), e);
        }
        return created;
    }

    private int pollOne(BillMailConfig config) throws Exception {
        String authCode = ProviderKeyCipher.decrypt(config.getAuthCodeCipher());
        Properties props = new Properties();
        props.put("mail.store.protocol", "imap");
        props.put("mail.imap.host", properties.getImapHost());
        props.put("mail.imap.port", String.valueOf(properties.getImapPort()));
        props.put("mail.imap.ssl.enable", "true");
        props.put("mail.imap.connectiontimeout", "15000");
        props.put("mail.imap.timeout", "30000");

        Session session = Session.getInstance(props, null);
        int created = 0;
        try (Store store = session.getStore("imap")) {
            store.connect(properties.getImapHost(), properties.getImapPort(), config.getEmail(), authCode);
            try (Folder inbox = store.getFolder("INBOX")) {
                inbox.open(Folder.READ_WRITE);
                SearchTerm term = new AndTerm(
                        new FromStringTerm(properties.getFromFilter()),
                        new FlagTerm(new Flags(Flags.Flag.SEEN), false));
                Message[] messages = inbox.search(term);
                int limit = Math.min(messages.length, properties.getFetchLimit());
                for (int i = 0; i < limit; i++) {
                    Message message = messages[i];
                    try {
                        if (processMessage(config, inbox, message)) {
                            created++;
                        }
                    } catch (Exception e) {
                        // 单封失败不影响其余邮件；不标记已读，下轮重试
                        log.warn("[bill-mail] 处理邮件失败（账号 {}）：{}", config.getEmail(), describe(e));
                    }
                }
            }
        }
        return created;
    }

    /** 处理单封邮件；返回是否生成了新记录。 */
    private boolean processMessage(BillMailConfig config, Folder inbox, Message message) throws Exception {
        String messageId = resolveMessageId(inbox, message);
        Long exists = recordMapper.selectCount(new LambdaQueryWrapper<BillMailRecord>()
                .eq(BillMailRecord::getUserId, config.getUserId())
                .eq(BillMailRecord::getMessageId, messageId));
        if (exists != null && exists > 0) {
            message.setFlag(Flags.Flag.SEEN, true);
            return false;
        }

        List<ZipAttachment> zips = new ArrayList<>();
        collectZipAttachments(message, zips);
        if (zips.isEmpty()) {
            // robot@xiaomi.com 的纯文本邮件（如验证码/通知）直接标记已读跳过
            message.setFlag(Flags.Flag.SEEN, true);
            return false;
        }

        ZipAttachment zip = zips.get(0);
        if (zip.data().length > properties.getMaxZipMb() * 1024L * 1024L) {
            message.setFlag(Flags.Flag.SEEN, true);
            log.warn("[bill-mail] 附件 {} 超过 {}MB 上限，跳过", zip.name(), properties.getMaxZipMb());
            return false;
        }

        LocalDateTime receivedAt = message.getReceivedDate() != null
                ? message.getReceivedDate().toInstant()
                .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
                : LocalDateTime.now();
        String subject = safeSubject(message);
        String fromAddr = resolveFrom(message);

        BillMailRecord record = new BillMailRecord();
        record.setUserId(config.getUserId());
        record.setMessageId(messageId);
        record.setSubject(truncate(subject, 255));
        record.setFromAddr(truncate(fromAddr, 128));
        record.setAttachmentName(truncate(zip.name(), 255));
        fillPeriod(record, zip.name());
        record.setStatus(BillMailRecord.STATUS_PENDING_CODE);
        record.setReceivedAt(receivedAt);
        recordMapper.insert(record);

        record.setZipPath(storage.saveZip(config.getUserId(), new java.io.ByteArrayInputStream(zip.data())));
        recordMapper.updateById(record);

        notifyUser(config.getUserId(), record, subject);
        message.setFlag(Flags.Flag.SEEN, true);
        return true;
    }

    /** 新邮件站内通知（消息中心复用 biz_notification）。 */
    private void notifyUser(Long userId, BillMailRecord record, String subject) {
        try {
            Notification notification = new Notification();
            notification.setAccountId(userId);
            notification.setBusinessType(ReminderBusinessType.BILL_MAIL);
            notification.setBusinessDate(LocalDate.now());
            notification.setTargetId(record.getId());
            notification.setTitle("收到小米账单邮件");
            String period = record.getPeriodStart() != null && record.getPeriodEnd() != null
                    ? record.getPeriodStart() + " ~ " + record.getPeriodEnd()
                    : (record.getAttachmentName() == null ? "" : record.getAttachmentName());
            notification.setContent("主题：" + (subject == null || subject.isBlank() ? "(无主题)" : subject)
                    + "\n账单区间：" + period
                    + "\n请到「账单邮箱」页填入解压码完成导入。");
            notification.setReadFlag(false);
            notificationMapper.insert(notification);
        } catch (Exception e) {
            // 通知失败不影响主流程
            log.warn("[bill-mail] 写入站内通知失败：{}", describe(e));
        }
    }

    private void collectZipAttachments(Part part, List<ZipAttachment> out) throws Exception {
        if (part.isMimeType("multipart/*")) {
            Multipart multipart = (Multipart) part.getContent();
            for (int i = 0; i < multipart.getCount(); i++) {
                collectZipAttachments(multipart.getBodyPart(i), out);
            }
            return;
        }
        String fileName = part.getFileName();
        if (fileName == null) {
            return;
        }
        String decoded;
        try {
            decoded = MimeUtility.decodeText(fileName);
        } catch (Exception e) {
            decoded = fileName;
        }
        if (!decoded.toLowerCase().endsWith(".zip")) {
            return;
        }
        out.add(new ZipAttachment(decoded, readAll(part.getInputStream())));
    }

    private String resolveMessageId(Folder inbox, Message message) throws Exception {
        try {
            String id = ((MimeMessage) message).getMessageID();
            if (id != null && !id.isBlank()) {
                return truncate(id.trim(), 255);
            }
        } catch (Exception ignored) {
            // 某些服务器不暴露 Message-ID，走内容摘要兜底
        }
        // 兜底：无 Message-ID 时用 from+subject+received+size 摘要去重
        String subject = safeSubject(message);
        LocalDateTime receivedAt = message.getReceivedDate() != null
                ? message.getReceivedDate().toInstant()
                .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
                : LocalDateTime.now();
        int hash = java.util.Objects.hash(resolveFrom(message), subject, receivedAt, message.getSize());
        return "hash:" + Integer.toHexString(hash);
    }

    private String resolveFrom(Message message) throws Exception {
        jakarta.mail.Address[] from = message.getFrom();
        if (from != null && from.length > 0 && from[0] instanceof InternetAddress address) {
            return address.getAddress();
        }
        return "";
    }

    private String safeSubject(Message message) throws Exception {
        String subject = message.getSubject();
        return subject == null ? "" : subject;
    }

    private void fillPeriod(BillMailRecord record, String attachmentName) {
        if (attachmentName == null) {
            return;
        }
        Matcher matcher = PERIOD_PATTERN.matcher(attachmentName);
        if (!matcher.find()) {
            return;
        }
        try {
            record.setPeriodStart(LocalDate.of(Integer.parseInt(matcher.group(1)),
                    Integer.parseInt(matcher.group(2)), Integer.parseInt(matcher.group(3))));
            record.setPeriodEnd(LocalDate.of(Integer.parseInt(matcher.group(4)),
                    Integer.parseInt(matcher.group(5)), Integer.parseInt(matcher.group(6))));
        } catch (Exception ignored) {
            // 附件名区间异常时不填 period，导入不受影响
        }
    }

    /** 清理已终态记录的过期 zip 文件（receivedAt 早于 retentionDays）。 */
    private void cleanupExpiredZips() {
        try {
            LocalDateTime threshold = LocalDateTime.now().minusDays(properties.getRetentionDays());
            List<BillMailRecord> stale = recordMapper.selectList(new LambdaQueryWrapper<BillMailRecord>()
                    .in(BillMailRecord::getStatus,
                            BillMailRecord.STATUS_IMPORTED,
                            BillMailRecord.STATUS_DISMISSED)
                    .isNotNull(BillMailRecord::getZipPath)
                    .lt(BillMailRecord::getReceivedAt, threshold));
            for (BillMailRecord record : stale) {
                storage.deleteZip(record.getZipPath());
                record.setZipPath(null);
                recordMapper.updateById(record);
            }
        } catch (Exception e) {
            log.warn("[bill-mail] 清理过期 zip 失败：{}", describe(e));
        }
    }

    private void touch(BillMailConfig config, String error) {
        try {
            BillMailConfig update = new BillMailConfig();
            update.setId(config.getId());
            update.setLastCheckAt(LocalDateTime.now());
            update.setLastError(error == null ? null : truncate(error, 500));
            configMapper.updateById(update);
        } catch (Exception ignored) {
            // 状态回写失败不影响轮询
        }
    }

    private byte[] readAll(InputStream in) throws java.io.IOException {
        try (InputStream input = in) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            input.transferTo(buffer);
            return buffer.toByteArray();
        }
    }

    private String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }

    private String describe(Exception e) {
        String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        return message.length() > 300 ? message.substring(0, 300) : message;
    }

    private record ZipAttachment(String name, byte[] data) {
    }
}
