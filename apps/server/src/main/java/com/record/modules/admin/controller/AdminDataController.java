package com.record.modules.admin.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.record.common.enums.CommonStatus;
import com.record.common.enums.LedgerTagType;
import com.record.common.enums.TagModuleType;
import com.record.common.enums.VisibilityType;
import com.record.common.model.ApiResponse;
import com.record.common.model.PageResult;
import com.record.common.util.PageQuery;
import com.record.modules.checkin.model.dto.CreateCheckinTaskRequest;
import com.record.modules.checkin.model.vo.CheckinRecordVO;
import com.record.modules.checkin.model.vo.CheckinTaskVO;
import com.record.modules.checkin.service.CheckinService;
import com.record.modules.diary.model.dto.CreateDiaryRequest;
import com.record.modules.diary.model.dto.UpdateDiaryRequest;
import com.record.modules.diary.model.vo.DiaryVO;
import com.record.modules.diary.service.DiaryService;
import com.record.modules.ledger.model.dto.CreateBookRequest;
import com.record.modules.ledger.model.dto.CreateLedgerEntryRequest;
import com.record.modules.ledger.model.dto.UpdateLedgerEntryRequest;
import com.record.modules.ledger.model.vo.LedgerBookVO;
import com.record.modules.ledger.model.vo.LedgerEntryVO;
import com.record.modules.ledger.service.LedgerService;
import com.record.modules.memorial.model.dto.CreateMemorialDayRequest;
import com.record.modules.memorial.model.dto.UpdateMemorialDayRequest;
import com.record.modules.memorial.model.vo.MemorialDayVO;
import com.record.modules.memorial.service.MemorialDayService;
import com.record.modules.recycle.model.vo.RecycleBinItemVO;
import com.record.modules.recycle.service.RecycleBinService;
import com.record.modules.reminder.model.dto.ReminderSettingRequest;
import com.record.modules.reminder.model.vo.NotificationVO;
import com.record.modules.reminder.model.vo.ReminderSettingVO;
import com.record.modules.reminder.service.ReminderService;
import com.record.modules.tag.model.dto.CreateFromTemplateRequest;
import com.record.modules.tag.model.dto.CreateTagRequest;
import com.record.modules.tag.model.dto.UpdateTagRequest;
import com.record.modules.tag.model.vo.TagVO;
import com.record.modules.tag.service.TagService;
import com.record.modules.user.mapper.UserMapper;
import com.record.modules.user.model.entity.User;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 管理台数据面：按 accountId 查看/维护任意账号的业务数据。
 *
 * <p>只有 admin / editor 能进入（SecurityConfig 对 /admin/** 做角色校验）。
 * 这里不另造查询逻辑，统一复用各业务 Service 以 accountId 为主语的既有实现，
 * 避免出现第二套口径。</p>
 */
@Tag(name = "管理台-数据面")
@RestController
@RequestMapping("/admin")
public class AdminDataController {

    private final UserMapper userMapper;
    private final DiaryService diaryService;
    private final CheckinService checkinService;
    private final LedgerService ledgerService;
    private final MemorialDayService memorialDayService;
    private final RecycleBinService recycleBinService;
    private final TagService tagService;
    private final ReminderService reminderService;

    public AdminDataController(UserMapper userMapper,
                               DiaryService diaryService,
                               CheckinService checkinService,
                               LedgerService ledgerService,
                               MemorialDayService memorialDayService,
                               RecycleBinService recycleBinService,
                               TagService tagService,
                               ReminderService reminderService) {
        this.userMapper = userMapper;
        this.diaryService = diaryService;
        this.checkinService = checkinService;
        this.ledgerService = ledgerService;
        this.memorialDayService = memorialDayService;
        this.recycleBinService = recycleBinService;
        this.tagService = tagService;
        this.reminderService = reminderService;
    }

    // ==================== 账号下拉 ====================

    @Operation(summary = "账号下拉（可搜索昵称/ID）")
    @GetMapping("/accounts")
    public ApiResponse<List<AccountOptionVO>> accounts(
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "60") int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 200);
        LambdaQueryWrapper<User> query = new LambdaQueryWrapper<User>()
                .isNull(User::getMergedIntoAccountId)
                .orderByDesc(User::getCreatedAt)
                .last("LIMIT " + safeLimit);
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            query.and(w -> {
                w.like(User::getNickname, kw);
                Long id = null;
                try {
                    id = Long.parseLong(kw);
                } catch (NumberFormatException ignored) {
                    // 非数字关键词只按昵称搜索
                }
                if (id != null) {
                    w.or().eq(User::getId, id);
                }
            });
        }
        List<AccountOptionVO> options = userMapper.selectList(query).stream()
                .map(AccountOptionVO::from)
                .toList();
        return ApiResponse.success(options);
    }

    // ==================== 日记 ====================

    @Operation(summary = "按账号分页查询日记")
    @GetMapping("/diaries")
    public ApiResponse<PageResult<DiaryVO>> diaries(
            @RequestParam Long accountId,
            PageQuery pageQuery,
            @RequestParam(required = false) VisibilityType visibility,
            @RequestParam(required = false) Long tagId,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.success(PageResult.from(
                diaryService.list(accountId, pageQuery, visibility, tagId, keyword)));
    }

    @Operation(summary = "日记详情")
    @GetMapping("/diaries/{id}")
    public ApiResponse<DiaryVO> diaryDetail(@RequestParam Long accountId, @PathVariable Long id) {
        return ApiResponse.success(diaryService.detail(accountId, id));
    }

    /**
     * 代账号新建日记。管理台写日记的入口（/diary/edit?accountId=）走这里，
     * 与 C 端 /diaries/create 的区别只是账号来自查询参数而不是登录态。
     */
    @Operation(summary = "代账号新建日记")
    @PostMapping("/diaries")
    public ApiResponse<DiaryVO> createDiary(@RequestParam Long accountId,
                                            @Valid @RequestBody CreateDiaryRequest request) {
        return ApiResponse.success(diaryService.create(accountId, request));
    }

    @Operation(summary = "代账号更新日记")
    @PutMapping("/diaries/{id}")
    public ApiResponse<DiaryVO> updateDiary(@RequestParam Long accountId,
                                            @PathVariable Long id,
                                            @Valid @RequestBody UpdateDiaryRequest request) {
        return ApiResponse.success(diaryService.update(accountId, id, request));
    }

    @Operation(summary = "删除日记（进回收站）")
    @DeleteMapping("/diaries/{id}")
    public ApiResponse<Void> deleteDiary(@RequestParam Long accountId, @PathVariable Long id) {
        diaryService.delete(accountId, id);
        return ApiResponse.success();
    }

    // ==================== 打卡 ====================

    @Operation(summary = "按账号分页查询打卡任务")
    @GetMapping("/checkin/tasks")
    public ApiResponse<PageResult<CheckinTaskVO>> checkinTasks(
            @RequestParam Long accountId, PageQuery pageQuery,
            @RequestParam(required = false) String name) {
        return ApiResponse.success(PageResult.from(
                checkinService.listTasks(accountId, pageQuery, name)));
    }

    @Operation(summary = "为账号创建打卡任务")
    @PostMapping("/checkin/tasks")
    public ApiResponse<CheckinTaskVO> createCheckinTask(
            @RequestParam Long accountId,
            @Valid @RequestBody CreateCheckinTaskRequest request) {
        return ApiResponse.success(checkinService.createTask(accountId, request));
    }

    @Operation(summary = "修改账号的打卡任务")
    @PutMapping("/checkin/tasks/{taskId}")
    public ApiResponse<CheckinTaskVO> updateCheckinTask(
            @RequestParam Long accountId,
            @PathVariable Long taskId,
            @Valid @RequestBody CreateCheckinTaskRequest request) {
        return ApiResponse.success(checkinService.updateTask(accountId, taskId, request));
    }

    @Operation(summary = "删除打卡任务")
    @DeleteMapping("/checkin/tasks/{taskId}")
    public ApiResponse<Void> deleteCheckinTask(@RequestParam Long accountId, @PathVariable Long taskId) {
        checkinService.deleteTask(accountId, taskId);
        return ApiResponse.success();
    }

    @Operation(summary = "按账号分页查询打卡记录")
    @GetMapping("/checkin/records")
    public ApiResponse<PageResult<CheckinRecordVO>> checkinRecords(
            @RequestParam Long accountId, PageQuery pageQuery,
            @RequestParam(required = false) String taskName,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate checkinDate) {
        return ApiResponse.success(PageResult.from(
                checkinService.listRecords(accountId, pageQuery, taskName, checkinDate)));
    }

    // ==================== 记账 ====================

    @Operation(summary = "按账号分页查询账本")
    @GetMapping("/ledger/books")
    public ApiResponse<PageResult<LedgerBookVO>> ledgerBooks(
            @RequestParam Long accountId, PageQuery pageQuery) {
        return ApiResponse.success(PageResult.from(
                ledgerService.listBooks(accountId, pageQuery)));
    }

    @Operation(summary = "为账号创建账本")
    @PostMapping("/ledger/books")
    public ApiResponse<LedgerBookVO> createLedgerBook(
            @RequestParam Long accountId,
            @Valid @RequestBody CreateBookRequest request) {
        return ApiResponse.success(ledgerService.createBook(accountId, request));
    }

    @Operation(summary = "按账号分页查询某年/某月流水")
    @GetMapping("/ledger/entries")
    public ApiResponse<PageResult<LedgerEntryVO>> ledgerEntries(
            @RequestParam Long accountId, PageQuery pageQuery,
            @RequestParam Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Long bookId) {
        return ApiResponse.success(PageResult.from(
                ledgerService.monthEntries(accountId, pageQuery, year, month, bookId)));
    }

    @Operation(summary = "为账号创建流水")
    @PostMapping("/ledger/entries")
    public ApiResponse<LedgerEntryVO> createLedgerEntry(
            @RequestParam Long accountId,
            @Valid @RequestBody CreateLedgerEntryRequest request) {
        return ApiResponse.success(ledgerService.createEntry(accountId, request));
    }

    @Operation(summary = "更新账号流水")
    @PutMapping("/ledger/entries/{id}")
    public ApiResponse<LedgerEntryVO> updateLedgerEntry(
            @RequestParam Long accountId, @PathVariable Long id,
            @Valid @RequestBody UpdateLedgerEntryRequest request) {
        return ApiResponse.success(ledgerService.updateEntry(accountId, id, request));
    }

    @Operation(summary = "删除账号流水")
    @DeleteMapping("/ledger/entries/{id}")
    public ApiResponse<Void> deleteLedgerEntry(@RequestParam Long accountId, @PathVariable Long id) {
        ledgerService.deleteEntry(accountId, id);
        return ApiResponse.success();
    }

    // ==================== 纪念日 ====================

    @Operation(summary = "按账号分页查询纪念日")
    @GetMapping("/memorials")
    public ApiResponse<PageResult<MemorialDayVO>> memorials(
            @RequestParam Long accountId, PageQuery pageQuery) {
        return ApiResponse.success(PageResult.from(
                memorialDayService.list(accountId, pageQuery)));
    }

    @Operation(summary = "为账号创建纪念日")
    @PostMapping("/memorials")
    public ApiResponse<MemorialDayVO> createMemorial(
            @RequestParam Long accountId,
            @Valid @RequestBody CreateMemorialDayRequest request) {
        return ApiResponse.success(memorialDayService.create(accountId, request));
    }

    @Operation(summary = "更新账号纪念日")
    @PutMapping("/memorials/{id}")
    public ApiResponse<MemorialDayVO> updateMemorial(
            @RequestParam Long accountId, @PathVariable Long id,
            @RequestBody UpdateMemorialDayRequest request) {
        return ApiResponse.success(memorialDayService.update(accountId, id, request));
    }

    @Operation(summary = "删除账号纪念日")
    @DeleteMapping("/memorials/{id}")
    public ApiResponse<Void> deleteMemorial(@RequestParam Long accountId, @PathVariable Long id) {
        memorialDayService.delete(accountId, id);
        return ApiResponse.success();
    }

    // ==================== 回收站 ====================

    @Operation(summary = "账号回收站列表")
    @GetMapping("/recycle-bin")
    public ApiResponse<List<RecycleBinItemVO>> recycleBin(@RequestParam Long accountId) {
        return ApiResponse.success(recycleBinService.list(accountId));
    }

    @Operation(summary = "恢复回收站内容")
    @PostMapping("/recycle-bin/{recycleId}/restore")
    public ApiResponse<Void> restoreRecycle(@RequestParam Long accountId, @PathVariable Long recycleId) {
        recycleBinService.restore(accountId, recycleId);
        return ApiResponse.success();
    }

    @Operation(summary = "彻底删除回收站内容")
    @DeleteMapping("/recycle-bin/{recycleId}")
    public ApiResponse<Void> forceDeleteRecycle(@RequestParam Long accountId, @PathVariable Long recycleId) {
        recycleBinService.forceDelete(accountId, recycleId);
        return ApiResponse.success();
    }

    // ==================== 标签 ====================

    @Operation(summary = "账号标签列表")
    @GetMapping("/tags")
    public ApiResponse<List<TagVO>> tags(
            @RequestParam Long accountId,
            @RequestParam(required = false) TagModuleType moduleType,
            @RequestParam(required = false) LedgerTagType ledgerType) {
        return ApiResponse.success(tagService.listUserTags(accountId, moduleType, ledgerType));
    }

    @Operation(summary = "标签模板列表")
    @GetMapping("/tag-templates")
    public ApiResponse<List<TagVO>> tagTemplates(
            @RequestParam(required = false) TagModuleType moduleType,
            @RequestParam(required = false) LedgerTagType ledgerType) {
        return ApiResponse.success(tagService.listTemplates(moduleType, ledgerType));
    }

    @Operation(summary = "为账号创建标签")
    @PostMapping("/tags")
    public ApiResponse<TagVO> createTag(@RequestParam Long accountId,
                                        @Valid @RequestBody CreateTagRequest request) {
        return ApiResponse.success(tagService.create(accountId, request));
    }

    @Operation(summary = "账号基于模板创建标签")
    @PostMapping("/tags/from-template")
    public ApiResponse<TagVO> createTagFromTemplate(@RequestParam Long accountId,
                                                    @Valid @RequestBody CreateFromTemplateRequest request) {
        return ApiResponse.success(tagService.createFromTemplate(accountId, request));
    }

    @Operation(summary = "更新账号标签")
    @PutMapping("/tags/{id}")
    public ApiResponse<TagVO> updateTag(@RequestParam Long accountId, @PathVariable Long id,
                                        @RequestBody UpdateTagRequest request) {
        return ApiResponse.success(tagService.update(accountId, id, request));
    }

    @Operation(summary = "删除账号标签")
    @DeleteMapping("/tags/{id}")
    public ApiResponse<Void> deleteTag(@RequestParam Long accountId, @PathVariable Long id) {
        tagService.delete(accountId, id);
        return ApiResponse.success();
    }

    // ==================== 提醒 / 通知 ====================

    @Operation(summary = "账号提醒设置")
    @GetMapping("/reminder-settings")
    public ApiResponse<ReminderSettingVO> reminderSettings(@RequestParam Long accountId) {
        return ApiResponse.success(reminderService.getSetting(accountId));
    }

    @Operation(summary = "保存账号提醒设置")
    @PutMapping("/reminder-settings")
    public ApiResponse<ReminderSettingVO> saveReminderSettings(@RequestParam Long accountId,
                                                               @RequestBody ReminderSettingRequest request) {
        return ApiResponse.success(reminderService.saveSetting(accountId, request));
    }

    @Operation(summary = "账号站内通知")
    @GetMapping("/notifications")
    public ApiResponse<List<NotificationVO>> notifications(
            @RequestParam Long accountId,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "20") int limit) {
        return ApiResponse.success(reminderService.listNotifications(accountId, unreadOnly, limit));
    }

    @Operation(summary = "标记账号单条通知已读")
    @PutMapping("/notifications/{id}/read")
    public ApiResponse<Void> markNotificationRead(@RequestParam Long accountId, @PathVariable Long id) {
        reminderService.markRead(accountId, id);
        return ApiResponse.success();
    }

    @Operation(summary = "标记账号全部通知已读")
    @PutMapping("/notifications/read-all")
    public ApiResponse<Integer> markAllNotificationsRead(@RequestParam Long accountId) {
        return ApiResponse.success(reminderService.markAllRead(accountId));
    }

    @Operation(summary = "手动触发提醒（admin 调试）")
    @PostMapping("/reminders/trigger/{scene}")
    public ApiResponse<ReminderService.DispatchResult> trigger(@PathVariable String scene) {
        ReminderService.DispatchResult result = switch (scene) {
            case "diary" -> reminderService.dispatchDiaryReminders();
            case "ledger" -> reminderService.dispatchDailyLedgerReminders();
            case "monthly" -> reminderService.dispatchMonthlyLedgerReminders();
            case "memorial" -> reminderService.dispatchMemorialReminders();
            default -> throw new IllegalArgumentException("未知提醒场景: " + scene);
        };
        return ApiResponse.success(result);
    }

    /** 账号下拉项：ID 以字符串下发，避免雪花 ID 在 JS 侧精度丢失。 */
    @io.swagger.v3.oas.annotations.media.Schema(description = "账号下拉项")
    public record AccountOptionVO(
            @JsonSerialize(using = ToStringSerializer.class) Long id,
            String nickname,
            String avatarPath,
            CommonStatus status) {
        static AccountOptionVO from(User user) {
            return new AccountOptionVO(user.getId(), user.getNickname(), user.getAvatarPath(), user.getStatus());
        }
    }
}