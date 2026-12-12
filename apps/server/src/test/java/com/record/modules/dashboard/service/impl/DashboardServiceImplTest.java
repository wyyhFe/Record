package com.record.modules.dashboard.service.impl;

import com.record.modules.dashboard.model.vo.DashboardStatsVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("DashboardServiceImpl 单元测试")
class DashboardServiceImplTest {

    @Mock
    private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private DashboardServiceImpl dashboardService;

    /** getStats 的站点级计数全部走 count()（jdbcTemplate.queryForObject）。 */
    private void stubCounts(long user, long diary, long checkin, long memorial, long knowledge) {
        when(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sys_account WHERE merged_into_account_id IS NULL", Long.class))
                .thenReturn(user);
        when(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM biz_diary WHERE deleted_at IS NULL", Long.class))
                .thenReturn(diary);
        when(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM biz_checkin_record", Long.class))
                .thenReturn(checkin);
        when(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM biz_memorial_day", Long.class))
                .thenReturn(memorial);
        when(jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM biz_knowledge_base", Long.class))
                .thenReturn(knowledge);
    }

    @Test
    @DisplayName("返回各模块的正确统计数据")
    void getStats_returnsCorrectCounts() {
        stubCounts(10L, 23L, 100L, 5L, 3L);

        DashboardStatsVO stats = dashboardService.getStats();

        assertEquals(10L, stats.getUserCount());
        assertEquals(23L, stats.getDiaryCount());
        assertEquals(100L, stats.getCheckinCount());
        assertEquals(5L, stats.getMemorialCount());
        assertEquals(3L, stats.getKnowledgeCount());
    }

    @Test
    @DisplayName("各模块为空时返回零")
    void getStats_emptyReturnsZeros() {
        stubCounts(0L, 0L, 0L, 0L, 0L);

        DashboardStatsVO stats = dashboardService.getStats();

        assertEquals(0L, stats.getUserCount());
        assertEquals(0L, stats.getDiaryCount());
        assertEquals(0L, stats.getCheckinCount());
        assertEquals(0L, stats.getMemorialCount());
        assertEquals(0L, stats.getKnowledgeCount());
    }
}
