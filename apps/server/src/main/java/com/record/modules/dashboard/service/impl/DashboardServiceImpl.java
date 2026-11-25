package com.record.modules.dashboard.service.impl;

import com.record.modules.checkin.mapper.CheckinRecordMapper;
import com.record.modules.dashboard.model.vo.DashboardStatsVO;
import com.record.modules.dashboard.service.DashboardService;
import com.record.modules.diary.mapper.DiaryMapper;
import com.record.modules.ledger.mapper.LedgerEntryMapper;
import com.record.modules.memorial.mapper.MemorialDayMapper;
import com.record.modules.user.mapper.UserMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 首页看板统计。
 *
 * <p>知识库统计原依赖 modules/knowledge 的 Mapper；AI 域已下沉到独立 Python 服务后，这里改为直接统计
 * biz_knowledge_base 表行数（表仍由 agent 侧拥有），避免 Java 保留对 AI 域的代码依赖。</p>
 */
@Service
public class DashboardServiceImpl implements DashboardService {

    private final UserMapper userMapper;
    private final DiaryMapper diaryMapper;
    private final CheckinRecordMapper checkinRecordMapper;
    private final LedgerEntryMapper ledgerEntryMapper;
    private final MemorialDayMapper memorialDayMapper;
    private final JdbcTemplate jdbcTemplate;

    public DashboardServiceImpl(UserMapper userMapper,
                                DiaryMapper diaryMapper,
                                CheckinRecordMapper checkinRecordMapper,
                                LedgerEntryMapper ledgerEntryMapper,
                                MemorialDayMapper memorialDayMapper,
                                JdbcTemplate jdbcTemplate) {
        this.userMapper = userMapper;
        this.diaryMapper = diaryMapper;
        this.checkinRecordMapper = checkinRecordMapper;
        this.ledgerEntryMapper = ledgerEntryMapper;
        this.memorialDayMapper = memorialDayMapper;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public DashboardStatsVO getStats() {
        return DashboardStatsVO.builder()
                .userCount(userMapper.selectCount(null))
                .diaryCount(diaryMapper.selectCount(null))
                .checkinCount(checkinRecordMapper.selectCount(null))
                .ledgerCount(ledgerEntryMapper.selectCount(null))
                .memorialCount(memorialDayMapper.selectCount(null))
                .knowledgeCount(jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM biz_knowledge_base", Long.class))
                .build();
    }
}