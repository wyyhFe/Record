package com.record.modules.diary.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.record.common.enums.VisibilityType;
import com.record.common.util.PageQuery;
import com.record.common.model.PageResult;
import com.record.modules.diary.model.dto.CreateDiaryRequest;
import com.record.modules.diary.model.dto.DiaryCommentRequest;
import com.record.modules.diary.model.dto.UpdateDiaryRequest;
import com.record.modules.diary.model.vo.DiaryCommentVO;
import com.record.modules.diary.model.vo.DiaryFootprintDetailVO;
import com.record.modules.diary.model.vo.DiaryFootprintVO;
import com.record.modules.diary.model.vo.DiaryMapPointVO;
import com.record.modules.diary.model.vo.DiaryVO;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public interface DiaryService {

    DiaryVO create(Long userId, CreateDiaryRequest request);

    DiaryVO update(Long userId, Long diaryId, UpdateDiaryRequest request);

    Page<DiaryVO> list(Long userId, PageQuery pageQuery, VisibilityType visibility, Long tagId, String keyword);

    DiaryVO detail(Long userId, Long diaryId);

    void delete(Long userId, Long diaryId);

    void restore(Long userId, Long diaryId);

    void forceDelete(Long userId, Long diaryId);

    List<DiaryVO> listByDate(Long userId, LocalDate date);

    /**
     * 查询足迹地图点位：当前账号、未删除、经纬度非空的日记，按记录日期倒序取最新若干条。
     * @param startDate 起始日期（含），null 表示不限
     * @param endDate 结束日期（含），null 表示不限
     */
    List<DiaryMapPointVO> mapPoints(Long userId, LocalDate startDate, LocalDate endDate);

    /**
     * 足迹地图数据：统计 + 筛选分面 + 点位（同一份结果，保证地图、列表、统计口径一致）。
     *
     * @param startDate   起始日期（含），null 表示不限
     * @param endDate     结束日期（含），null 表示不限
     * @param province    省份筛选，空表示不限
     * @param city        城市筛选，空表示不限
     * @param contentType 内容筛选：ALL / IMAGE / VIDEO，空视为 ALL
     */
    DiaryFootprintVO footprint(Long userId, LocalDate startDate, LocalDate endDate,
                               String province, String city, String contentType);

    /**
     * 足迹相册按需数据：正文摘要 + 全部图片。只返回当前账号自己的日记。
     */
    List<DiaryFootprintDetailVO> footprintDetails(Long userId, List<Long> ids);

    long countByUser(Long userId);

    void toggleLike(Long userId, Long diaryId);

    void comment(Long userId, Long diaryId, DiaryCommentRequest request);

    /**
     * 删除评论。仅评论作者可删除。
     */
    void deleteComment(Long userId, Long commentId);

    /**
     * 分页查询评论列表。
     */
    PageResult<DiaryCommentVO> comments(Long userId, Long diaryId, int page, int size);

    /**
     * 按日期范围批量统计每天的日记数量。
     * 一次查询完成，比逐天查询高效 N 倍。
     *
     * @return Map<日期, 数量>
     */
    Map<LocalDate, Long> countByDateRange(Long userId, LocalDate start, LocalDate end);

    /**
     * 日记大厅：分页查询所有用户的公开日记。
     */
    Page<DiaryVO> hall(PageQuery pageQuery);

    /**
     * 查询指定用户的公开日记（供他人主页展示）。
     */
    Page<DiaryVO> publicListByUser(Long userId, PageQuery pageQuery);

    /**
     * 查看公开日记详情（不需要是日记所有者，但日记必须是 PUBLIC）。
     */
    DiaryVO publicDetail(Long diaryId);

    /**
     * 统计指定用户的公开日记数量。
     */
    long countPublicByUser(Long userId);
}
