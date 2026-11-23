package com.record.modules.ledger.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.record.modules.ledger.model.entity.LedgerEntry;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface LedgerEntryMapper extends BaseMapper<LedgerEntry> {

    /**
     * 按账本统计：累计笔数 + 本月支出金额。
     * 单条 SQL 一次 GROUP BY，账本管理页用；不含软删除记录。
     */
    @Select("""
        SELECT book_id AS bookId,
               COUNT(*) AS entryCount,
               COALESCE(SUM(CASE WHEN type = 2 AND entry_date BETWEEN #{start} AND #{end}
                                 THEN amount ELSE 0 END), 0) AS monthExpense
        FROM biz_ledger_entry
        WHERE account_id = #{userId} AND deleted_at IS NULL
        GROUP BY book_id
        """)
    List<Map<String, Object>> countByBook(@Param("userId") Long userId,
                                          @Param("start") LocalDate start,
                                          @Param("end") LocalDate end);
}
