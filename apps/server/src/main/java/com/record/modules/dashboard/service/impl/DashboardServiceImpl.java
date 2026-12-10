package com.record.modules.dashboard.service.impl;

import com.record.modules.dashboard.model.vo.DashboardStatsVO;
import com.record.modules.dashboard.service.DashboardService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 首页看板统计。
 *
 * <p>统计口径：日记/记账排除软删除；打卡按记录数；知识库表由 agent 侧拥有，这里只读计数。</p>
 *
 * <p>活动缎带需要"按天"数据：统一用 JdbcTemplate 聚合，避免为看板再引入 5 个 Mapper 依赖。</p>
 */
@Service
public class DashboardServiceImpl implements DashboardService {

    private static final int ACTIVITY_DAYS = 14;

    private final JdbcTemplate jdbcTemplate;

    public DashboardServiceImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public DashboardStatsVO getStats() {
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(ACTIVITY_DAYS - 1L);

        Map<LocalDate, Long> diaryByDay = dailyCount(
                "SELECT record_date, COUNT(*) FROM biz_diary"
                        + " WHERE deleted_at IS NULL AND record_date BETWEEN ? AND ?"
                        + " GROUP BY record_date", start, today);
        Map<LocalDate, Long> checkinByDay = dailyCount(
                "SELECT checkin_date, COUNT(*) FROM biz_checkin_record"
                        + " WHERE checkin_date BETWEEN ? AND ?"
                        + " GROUP BY checkin_date", start, today);
        Map<LocalDate, Long> ledgerByDay = dailyCount(
                "SELECT entry_date, COUNT(*) FROM biz_ledger_entry"
                        + " WHERE deleted_at IS NULL AND entry_date BETWEEN ? AND ?"
                        + " GROUP BY entry_date", start, today);

        List<DashboardStatsVO.DailyActivityVO> activity = new ArrayList<>(ACTIVITY_DAYS);
        for (int i = 0; i < ACTIVITY_DAYS; i++) {
            LocalDate date = start.plusDays(i);
            activity.add(DashboardStatsVO.DailyActivityVO.builder()
                    .date(date)
                    .diaryCount(diaryByDay.getOrDefault(date, 0L))
                    .checkinCount(checkinByDay.getOrDefault(date, 0L))
                    .ledgerCount(ledgerByDay.getOrDefault(date, 0L))
                    .build());
        }

        return DashboardStatsVO.builder()
                .userCount(count("SELECT COUNT(*) FROM sys_account WHERE merged_into_account_id IS NULL"))
                .diaryCount(count("SELECT COUNT(*) FROM biz_diary WHERE deleted_at IS NULL"))
                .checkinCount(count("SELECT COUNT(*) FROM biz_checkin_record"))
                .ledgerCount(count("SELECT COUNT(*) FROM biz_ledger_entry WHERE deleted_at IS NULL"))
                .memorialCount(count("SELECT COUNT(*) FROM biz_memorial_day"))
                .knowledgeCount(count("SELECT COUNT(*) FROM biz_knowledge_base"))
                .todayDiaryCount(diaryByDay.getOrDefault(today, 0L))
                .todayCheckinCount(checkinByDay.getOrDefault(today, 0L))
                .todayLedgerCount(ledgerByDay.getOrDefault(today, 0L))
                .dailyActivity(activity)
                .build();
    }

    private long count(String sql) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class);
        return value == null ? 0L : value;
    }

    private Map<LocalDate, Long> dailyCount(String sql, LocalDate start, LocalDate end) {
        Map<LocalDate, Long> result = new HashMap<>();
        jdbcTemplate.query(sql, rs -> {
            LocalDate date = rs.getDate(1).toLocalDate();
            result.put(date, rs.getLong(2));
        }, start, end);
        return result;
    }
}