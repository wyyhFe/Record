package com.record.internal;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.common.enums.CommonStatus;
import com.record.internal.model.InternalCheckinStatVO;
import com.record.internal.model.InternalDiarySummaryVO;
import com.record.internal.model.InternalMemorialUpcomingVO;
import com.record.modules.checkin.mapper.CheckinRecordMapper;
import com.record.modules.checkin.mapper.CheckinTaskMapper;
import com.record.modules.checkin.model.entity.CheckinRecord;
import com.record.modules.checkin.model.entity.CheckinTask;
import com.record.modules.diary.mapper.DiaryMapper;
import com.record.modules.diary.model.entity.Diary;
import com.record.modules.memorial.mapper.MemorialDayMapper;
import com.record.modules.memorial.model.entity.MemorialDay;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 内部只读聚合服务（供 Python agent 生成周报/月报）。
 *
 * <p>刻意不复用各业务 Service：那些方法会带鉴权上下文/回收站/可见性等业务语义，
 * 而周报只需要「这个人这段时间记了什么」的裸数据。这里直接读 mapper，只读不改。</p>
 */
@Service
@RequiredArgsConstructor
public class InternalReportService {

    /** 单篇日记摘要上限（防止长正文撑爆 LLM 上下文）。 */
    private static final int DIARY_SUMMARY_MAX_LEN = 200;

    private final DiaryMapper diaryMapper;
    private final CheckinTaskMapper checkinTaskMapper;
    private final CheckinRecordMapper checkinRecordMapper;
    private final MemorialDayMapper memorialDayMapper;

    /** 区间日记摘要（按记录日期升序，最多 limit 条）。 */
    public List<InternalDiarySummaryVO> diaries(Long userId, LocalDate startDate, LocalDate endDate, int limit) {
        List<Diary> diaries = diaryMapper.selectList(new LambdaQueryWrapper<Diary>()
                .eq(Diary::getAccountId, userId)
                .isNull(Diary::getDeletedAt)
                .ge(Diary::getRecordDate, startDate)
                .le(Diary::getRecordDate, endDate)
                .orderByAsc(Diary::getRecordDate)
                .last("LIMIT " + limit));
        return diaries.stream()
                .map(diary -> InternalDiarySummaryVO.builder()
                        .id(diary.getId())
                        .title(diary.getTitle())
                        .summary(truncate(diary.getContent()))
                        .recordDate(diary.getRecordDate())
                        .mood(diary.getMood())
                        .weather(diary.getWeather())
                        .build())
                .toList();
    }

    /** 各打卡任务在区间内的完成情况。 */
    public List<InternalCheckinStatVO> checkins(Long userId, LocalDate startDate, LocalDate endDate) {
        List<CheckinTask> tasks = checkinTaskMapper.selectList(new LambdaQueryWrapper<CheckinTask>()
                .eq(CheckinTask::getAccountId, userId)
                .eq(CheckinTask::getStatus, CommonStatus.ENABLED));
        if (tasks.isEmpty()) {
            return List.of();
        }

        List<Long> taskIds = tasks.stream().map(CheckinTask::getId).toList();
        List<CheckinRecord> records = checkinRecordMapper.selectList(new LambdaQueryWrapper<CheckinRecord>()
                .eq(CheckinRecord::getAccountId, userId)
                .in(CheckinRecord::getTaskId, taskIds)
                .ge(CheckinRecord::getCheckinDate, startDate)
                .le(CheckinRecord::getCheckinDate, endDate));
        Map<Long, Long> daysByTask = records.stream()
                .collect(Collectors.groupingBy(CheckinRecord::getTaskId, Collectors.counting()));

        long totalDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        return tasks.stream()
                .map(task -> {
                    long completed = daysByTask.getOrDefault(task.getId(), 0L);
                    return InternalCheckinStatVO.builder()
                            .taskName(task.getName())
                            .completedDays(completed)
                            .totalDays(totalDays)
                            .completionRate(totalDays == 0 ? 0d
                                    : BigDecimal.valueOf(completed)
                                            .divide(BigDecimal.valueOf(totalDays), 2, RoundingMode.HALF_UP)
                                            .doubleValue())
                            .build();
                })
                .toList();
    }

    /** 未来 days 天内即将到来的纪念日（每年重复的按今年推算）。 */
    public List<InternalMemorialUpcomingVO> upcomingMemorials(Long userId, int days) {
        LocalDate today = LocalDate.now();
        LocalDate limit = today.plusDays(days);
        List<MemorialDay> memorials = memorialDayMapper.selectList(new LambdaQueryWrapper<MemorialDay>()
                .eq(MemorialDay::getAccountId, userId)
                .eq(MemorialDay::getStatus, CommonStatus.ENABLED));

        return memorials.stream()
                .map(memorial -> toUpcoming(memorial, today))
                .filter(item -> item != null && !item.getMemorialDate().isAfter(limit))
                .sorted((a, b) -> a.getMemorialDate().compareTo(b.getMemorialDate()))
                .toList();
    }

    /** 每年重复的纪念日按今年（若今年已过则明年）推算下一次；非重复的用原日期。 */
    private InternalMemorialUpcomingVO toUpcoming(MemorialDay memorial, LocalDate today) {
        LocalDate base = memorial.getMemorialDate();
        if (base == null) {
            return null;
        }
        LocalDate next;
        if (Boolean.TRUE.equals(memorial.getAnnualRepeat())) {
            next = base.withYear(today.getYear());
            if (next.isBefore(today)) {
                next = next.plusYears(1);
            }
        } else {
            next = base;
            if (next.isBefore(today)) {
                return null; // 一次性纪念日已过，不再提醒
            }
        }
        return InternalMemorialUpcomingVO.builder()
                .title(memorial.getTitle())
                .memorialDate(next)
                .daysUntil(ChronoUnit.DAYS.between(today, next))
                .annualRepeat(memorial.getAnnualRepeat())
                .build();
    }

    private String truncate(String content) {
        if (content == null) {
            return null;
        }
        String trimmed = content.trim();
        return trimmed.length() <= DIARY_SUMMARY_MAX_LEN
                ? trimmed
                : trimmed.substring(0, DIARY_SUMMARY_MAX_LEN) + "…";
    }
}
