package com.record.modules.billmail.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.record.common.enums.LedgerTagType;
import com.record.common.enums.LedgerType;
import com.record.common.enums.TagModuleType;
import com.record.common.exception.BusinessException;
import com.record.common.exception.ErrorCode;
import com.record.common.model.PageResult;
import com.record.common.util.PageQuery;
import com.record.modules.ai.provider.ProviderKeyCipher;
import com.record.modules.billmail.listener.BillMailImapListener;
import com.record.modules.billmail.listener.BillMailStorage;
import com.record.modules.billmail.mapper.BillMailConfigMapper;
import com.record.modules.billmail.mapper.BillMailRecordMapper;
import com.record.modules.billmail.model.dto.BillMailConfigRequest;
import com.record.modules.billmail.model.dto.BillMailImportRequest;
import com.record.modules.billmail.model.entity.BillMailConfig;
import com.record.modules.billmail.model.entity.BillMailRecord;
import com.record.modules.billmail.model.vo.BillMailConfigVO;
import com.record.modules.billmail.model.vo.BillMailImportResultVO;
import com.record.modules.billmail.model.vo.BillMailRecordVO;
import com.record.modules.billmail.parser.BillXlsxParser;
import com.record.modules.billmail.service.BillMailService;
import com.record.modules.ledger.model.dto.CreateBookRequest;
import com.record.modules.ledger.model.dto.CreateLedgerEntryRequest;
import com.record.modules.ledger.model.vo.LedgerBookVO;
import com.record.modules.ledger.service.LedgerService;
import com.record.modules.tag.model.dto.CreateTagRequest;
import com.record.modules.tag.model.vo.TagVO;
import com.record.modules.tag.service.TagService;
import jakarta.mail.Session;
import jakarta.mail.Store;
import lombok.extern.slf4j.Slf4j;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.exception.ZipException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;

/**
 * 账单邮箱服务实现。
 * 导入链路：zip4j 解压（用户填解压码）→ POI 解析 xlsx →
 * 「记账分类」映射为用户标签（没有则自动创建，支出/收入分侧）→ LedgerService.createEntry 逐条入账。
 */
@Slf4j
@Service
public class BillMailServiceImpl implements BillMailService {

    private static final String DEFAULT_BOOK_NAME = "小米钱包";
    private static final String FALLBACK_TAG_NAME = "未分类";

    private final BillMailConfigMapper configMapper;
    private final BillMailRecordMapper recordMapper;
    private final BillMailStorage storage;
    private final BillMailImapListener imapListener;
    private final LedgerService ledgerService;
    private final TagService tagService;
    private final TransactionTemplate transactionTemplate;

    public BillMailServiceImpl(BillMailConfigMapper configMapper,
                               BillMailRecordMapper recordMapper,
                               BillMailStorage storage,
                               BillMailImapListener imapListener,
                               LedgerService ledgerService,
                               TagService tagService,
                               PlatformTransactionManager transactionManager) {
        this.configMapper = configMapper;
        this.recordMapper = recordMapper;
        this.storage = storage;
        this.imapListener = imapListener;
        this.ledgerService = ledgerService;
        this.tagService = tagService;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    // ---------------------------------------------------------------- 配置

    @Override
    public BillMailConfigVO getConfig(Long userId) {
        BillMailConfig config = findConfig(userId);
        if (config == null) {
            return null;
        }
        return toConfigVO(config);
    }

    @Override
    public BillMailConfigVO saveConfig(Long userId, BillMailConfigRequest request) {
        if (!ProviderKeyCipher.kekAvailable()) {
            throw new BusinessException(ErrorCode.BILL_MAIL_ERROR,
                    "服务端未配置主密钥环境变量 APP_AI_PROVIDER_KEK，无法加密授权码");
        }
        String authCode = request.getAuthCode() == null ? "" : request.getAuthCode().trim();
        BillMailConfig existing = findConfig(userId);
        boolean creating = existing == null;
        if (creating && authCode.isEmpty()) {
            throw new BusinessException(ErrorCode.BILL_MAIL_ERROR, "首次配置请填写 QQ 邮箱 IMAP 授权码");
        }

        String cipher = authCode.isEmpty()
                ? existing.getAuthCodeCipher()
                : ProviderKeyCipher.encrypt(authCode);
        // 保存前做连通性校验，授权码错误第一时间暴露
        verifyImapLogin(request.getEmail(), authCode.isEmpty() ? null : authCode, existing, creating);

        BillMailConfig config = new BillMailConfig();
        config.setUserId(userId);
        config.setEmail(request.getEmail().trim());
        config.setAuthCodeCipher(cipher);
        config.setEnabled(request.getEnabled() == null || request.getEnabled());
        if (creating) {
            configMapper.insert(config);
        } else {
            config.setId(existing.getId());
            configMapper.updateById(config);
        }
        return toConfigVO(config);
    }

    /** 用待保存的凭据试连一次 IMAP，失败直接抛业务异常。 */
    private void verifyImapLogin(String email, String authCode, BillMailConfig existing, boolean creating) {
        String effectiveCode = authCode != null ? authCode : ProviderKeyCipher.decrypt(existing.getAuthCodeCipher());
        Properties props = new Properties();
        props.put("mail.store.protocol", "imap");
        props.put("mail.imap.ssl.enable", "true");
        props.put("mail.imap.connectiontimeout", "15000");
        props.put("mail.imap.timeout", "15000");
        try (Store store = Session.getInstance(props, null).getStore("imap")) {
            store.connect("imap.qq.com", 993, email, effectiveCode);
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.BILL_MAIL_ERROR,
                    "邮箱连通失败，请检查邮箱地址与授权码（QQ 邮箱需先在设置-账户里开启 IMAP 并生成授权码）："
                            + describe(e));
        }
    }

    // ---------------------------------------------------------------- 记录列表

    @Override
    public PageResult<BillMailRecordVO> listRecords(Long userId, String status, PageQuery pageQuery) {
        LambdaQueryWrapper<BillMailRecord> wrapper = new LambdaQueryWrapper<BillMailRecord>()
                .eq(BillMailRecord::getUserId, userId)
                .orderByDesc(BillMailRecord::getReceivedAt);
        if (status != null && !status.isBlank()) {
            wrapper.eq(BillMailRecord::getStatus, status.trim());
        }
        Page<BillMailRecord> page = recordMapper.selectPage(pageQuery.toPage(), wrapper);
        List<BillMailRecordVO> list = page.getRecords().stream().map(this::toRecordVO).toList();
        PageResult<BillMailRecordVO> result = new PageResult<>();
        result.setList(list);
        result.setTotal(page.getTotal());
        result.setPageNum(page.getCurrent());
        result.setPageSize(page.getSize());
        return result;
    }

    // ---------------------------------------------------------------- 导入

    @Override
    public BillMailImportResultVO importRecord(Long userId, Long recordId, BillMailImportRequest request) {
        BillMailRecord record = requireOwnedRecord(userId, recordId);
        if (!BillMailRecord.STATUS_PENDING_CODE.equals(record.getStatus())
                && !BillMailRecord.STATUS_FAILED.equals(record.getStatus())) {
            throw new BusinessException(ErrorCode.BILL_MAIL_ERROR,
                    "该邮件已导入或已忽略，不能重复导入");
        }
        Path zipPath = storage.resolve(record.getZipPath());
        if (zipPath == null || !Files.exists(zipPath)) {
            throw new BusinessException(ErrorCode.BILL_MAIL_ERROR,
                    "zip 附件已被清理或未落盘，无法导入；请等待新邮件后重试");
        }

        LedgerBookVO book = resolveBook(userId, request.getBookId());
        Path tempDir = createTempDir();
        try {
            unzip(zipPath, tempDir, request.getPassword());
            Path xlsx = findXlsx(tempDir);
            BillXlsxParser.ParseResult parsed = parseXlsx(xlsx);
            if (parsed.rows().isEmpty()) {
                throw new BusinessException(ErrorCode.BILL_MAIL_ERROR,
                        "账单文件里没有可导入的行（共 " + parsed.skipped() + " 行被跳过）");
            }

            ImportOutcome outcome = transactionTemplate.execute(status ->
                    importRows(userId, book.getId(), parsed));
            markRecordImported(record.getId(), outcome.imported(), parsed.skipped(), null);
            return BillMailImportResultVO.builder()
                    .recordId(record.getId())
                    .status(BillMailRecord.STATUS_IMPORTED)
                    .importedCount(outcome.imported())
                    .skippedRows(parsed.skipped())
                    .failedRows(parsed.errors().stream().limit(20).toList())
                    .bookId(book.getId())
                    .bookName(book.getName())
                    .build();
        } catch (BusinessException e) {
            markRecordImported(record.getId(), 0, 0, truncate(e.getMessage(), 1000));
            throw e;
        } catch (Exception e) {
            log.error("[bill-mail] 导入失败 recordId={}", recordId, e);
            markRecordImported(record.getId(), 0, 0, truncate(describe(e), 1000));
            throw new BusinessException(ErrorCode.BILL_MAIL_ERROR, "导入失败：" + describe(e));
        } finally {
            deleteRecursively(tempDir);
        }
    }

    /** 事务内：逐行建标签+入账；任一行失败整体回滚。 */
    private ImportOutcome importRows(Long userId, Long bookId, BillXlsxParser.ParseResult parsed) {
        Map<String, Long> expenseTags = loadTagMap(userId, LedgerTagType.EXPENSE);
        Map<String, Long> incomeTags = loadTagMap(userId, LedgerTagType.INCOME);
        int imported = 0;
        for (BillXlsxParser.ParsedBillRow row : parsed.rows()) {
            Map<String, Long> tagMap = row.income() ? incomeTags : expenseTags;
            Long tagId = tagMap.computeIfAbsent(normalizeTag(row.category()),
                    name -> createTag(userId, name, row.income()));
            CreateLedgerEntryRequest entry = new CreateLedgerEntryRequest();
            entry.setBookId(bookId);
            entry.setType(row.income() ? LedgerType.INCOME : LedgerType.EXPENSE);
            entry.setAmount(row.amount());
            entry.setEntryDate(row.entryDate());
            entry.setRemark(buildRemark(row));
            entry.setTagIds(List.of(tagId));
            ledgerService.createEntry(userId, entry);
            imported++;
        }
        return new ImportOutcome(imported);
    }

    private record ImportOutcome(int imported) {
    }

    /** 导入后置状态回写（独立事务，避免被业务异常连带回滚）。 */
    private void markRecordImported(Long recordId, int importedCount, int skipped, String error) {
        BillMailRecord update = new BillMailRecord();
        update.setId(recordId);
        if (error != null) {
            update.setStatus(BillMailRecord.STATUS_FAILED);
            update.setErrorMessage(error);
        } else {
            update.setStatus(BillMailRecord.STATUS_IMPORTED);
            update.setImportedCount(importedCount);
            update.setErrorMessage(skipped > 0 ? "导入完成，跳过 " + skipped + " 行" : null);
        }
        recordMapper.updateById(update);
    }

    private LedgerBookVO resolveBook(Long userId, Long bookId) {
        if (bookId != null) {
            try {
                return ledgerService.findBook(userId, bookId);
            } catch (BusinessException e) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "导入目标账本不存在或无权限");
            }
        }
        Page<LedgerBookVO> books = ledgerService.listBooks(userId,
                PageQuery.builder().current(1).size(1).build());
        if (!books.getRecords().isEmpty()) {
            return books.getRecords().get(0);
        }
        return ledgerService.createBook(userId, new CreateBookRequest() {{
            setName(DEFAULT_BOOK_NAME);
            setDescription("小米钱包账单自动导入");
        }});
    }

    private void unzip(Path zipPath, Path targetDir, String password) {
        try {
            ZipFile zipFile = new ZipFile(zipPath.toFile());
            if (zipFile.isEncrypted()) {
                zipFile.setPassword(password.toCharArray());
            }
            zipFile.extractAll(targetDir.toString());
        } catch (ZipException e) {
            if (e.getType() == ZipException.Type.WRONG_PASSWORD) {
                throw new BusinessException(ErrorCode.BILL_MAIL_PASSWORD_WRONG);
            }
            throw new BusinessException(ErrorCode.BILL_MAIL_ERROR, "解压失败：" + describe(e));
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.BILL_MAIL_ERROR, "解压失败：" + describe(e));
        }
    }

    private Path findXlsx(Path tempDir) throws IOException {
        try (Stream<Path> files = Files.walk(tempDir)) {
            return files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase().endsWith(".xlsx"))
                    .findFirst()
                    .orElseThrow(() -> new BusinessException(ErrorCode.BILL_MAIL_ERROR,
                            "zip 内没有找到 xlsx 账单文件"));
        }
    }

    private BillXlsxParser.ParseResult parseXlsx(Path xlsx) {
        try (InputStream in = Files.newInputStream(xlsx)) {
            return BillXlsxParser.parse(in);
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.BILL_MAIL_ERROR, "账单文件解析失败：" + describe(e));
        }
    }

    // ---------------------------------------------------------------- 忽略/手动检查

    @Override
    public void dismissRecord(Long userId, Long recordId) {
        BillMailRecord record = requireOwnedRecord(userId, recordId);
        BillMailRecord update = new BillMailRecord();
        update.setId(record.getId());
        update.setStatus(BillMailRecord.STATUS_DISMISSED);
        recordMapper.updateById(update);
    }

    @Override
    public int checkNow(Long userId) {
        BillMailConfig config = findConfig(userId);
        if (config == null) {
            throw new BusinessException(ErrorCode.BILL_MAIL_ERROR, "请先在「账单邮箱」页配置邮箱与授权码");
        }
        try {
            return imapListener.pollForUser(config);
        } catch (IllegalStateException e) {
            throw new BusinessException(ErrorCode.BILL_MAIL_ERROR, e.getMessage());
        }
    }

    // ---------------------------------------------------------------- 私有工具

    private Map<String, Long> loadTagMap(Long userId, LedgerTagType ledgerType) {
        Map<String, Long> map = new HashMap<>();
        for (TagVO tag : tagService.listUserTags(userId, TagModuleType.LEDGER, ledgerType)) {
            map.putIfAbsent(tag.getName(), tag.getId());
        }
        return map;
    }

    private Long createTag(Long userId, String name, boolean income) {
        CreateTagRequest request = new CreateTagRequest();
        request.setName(name);
        request.setModuleType(TagModuleType.LEDGER);
        request.setLedgerType(income ? LedgerTagType.INCOME : LedgerTagType.EXPENSE);
        return tagService.create(userId, request).getId();
    }

    private String normalizeTag(String category) {
        String name = category == null ? "" : category.trim();
        return name.isEmpty() ? FALLBACK_TAG_NAME : name;
    }

    private String buildRemark(BillXlsxParser.ParsedBillRow row) {
        if (row.remark() != null && !row.remark().isBlank()) {
            return row.remark().trim();
        }
        String category = row.category() == null ? "" : row.category().trim();
        String sub = row.subCategory() == null ? "" : row.subCategory().trim();
        if (category.isEmpty() && sub.isEmpty()) {
            return FALLBACK_TAG_NAME;
        }
        return sub.isEmpty() ? category : category + "-" + sub;
    }

    private BillMailRecord requireOwnedRecord(Long userId, Long recordId) {
        BillMailRecord record = recordMapper.selectById(recordId);
        if (record == null || !record.getUserId().equals(userId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "导入记录不存在");
        }
        return record;
    }

    private BillMailConfig findConfig(Long userId) {
        List<BillMailConfig> configs = configMapper.selectList(
                new LambdaQueryWrapper<BillMailConfig>().eq(BillMailConfig::getUserId, userId));
        return configs.isEmpty() ? null : configs.get(0);
    }

    private BillMailConfigVO toConfigVO(BillMailConfig config) {
        String hint;
        try {
            hint = ProviderKeyCipher.hint(ProviderKeyCipher.decrypt(config.getAuthCodeCipher()));
        } catch (Exception e) {
            hint = null;
        }
        return BillMailConfigVO.builder()
                .id(config.getId())
                .email(config.getEmail())
                .authCodeHint(hint)
                .enabled(config.getEnabled())
                .lastCheckAt(config.getLastCheckAt())
                .lastError(config.getLastError())
                .build();
    }

    private BillMailRecordVO toRecordVO(BillMailRecord record) {
        Path zipPath = storage.resolve(record.getZipPath());
        return BillMailRecordVO.builder()
                .id(record.getId())
                .subject(record.getSubject())
                .fromAddr(record.getFromAddr())
                .attachmentName(record.getAttachmentName())
                .periodStart(record.getPeriodStart())
                .periodEnd(record.getPeriodEnd())
                .status(record.getStatus())
                .importedCount(record.getImportedCount())
                .errorMessage(record.getErrorMessage())
                .receivedAt(record.getReceivedAt())
                .zipAvailable(zipPath != null && Files.exists(zipPath))
                .build();
    }

    private Path createTempDir() {
        try {
            return Files.createTempDirectory("bill-mail-");
        } catch (IOException e) {
            throw new BusinessException(ErrorCode.BILL_MAIL_ERROR, "创建临时目录失败：" + describe(e));
        }
    }

    private void deleteRecursively(Path dir) {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (Stream<Path> stream = Files.walk(dir)) {
            stream.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                    // 清理失败无碍
                }
            });
        } catch (IOException ignored) {
            // 清理失败无碍
        }
    }

    private String describe(Exception e) {
        String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        return message.length() > 300 ? message.substring(0, 300) : message;
    }

    private String truncate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }
}
