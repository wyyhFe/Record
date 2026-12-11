package com.record.modules.diary.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.record.common.enums.ResourceType;
import com.record.common.enums.VisibilityType;
import com.record.common.exception.DiaryException;
import com.record.common.context.AccountContext;
import com.record.common.context.UserContext;
import com.record.common.util.AuthUtil;
import com.record.common.util.PageQuery;
import com.record.common.cache.DictionaryCacheService;
import com.record.common.model.PageResult;
import com.record.modules.diary.mapper.DiaryCommentMapper;
import com.record.modules.diary.mapper.DiaryLikeMapper;
import com.record.modules.diary.mapper.DiaryMapper;
import com.record.modules.diary.mapper.DiaryMediaMapper;
import com.record.modules.diary.mapper.DiaryTagRelMapper;
import com.record.modules.diary.model.dto.CreateDiaryRequest;
import com.record.modules.diary.model.dto.DiaryCommentRequest;
import com.record.modules.diary.model.dto.DiaryLocationDTO;
import com.record.modules.diary.model.dto.DiaryMediaDTO;
import com.record.modules.diary.model.dto.UpdateDiaryRequest;
import com.record.modules.diary.model.entity.Diary;
import com.record.modules.diary.model.entity.DiaryComment;
import com.record.modules.diary.model.entity.DiaryLike;
import com.record.modules.diary.model.entity.DiaryMedia;
import com.record.modules.diary.model.entity.DiaryTagRel;
import com.record.modules.diary.model.vo.DiaryCommentVO;
import com.record.modules.diary.model.vo.DiaryFootprintCityVO;
import com.record.modules.diary.model.vo.DiaryFootprintDetailVO;
import com.record.modules.diary.model.vo.DiaryFootprintPointVO;
import com.record.modules.diary.model.vo.DiaryFootprintStatsVO;
import com.record.modules.diary.model.vo.DiaryFootprintVO;
import com.record.modules.diary.model.vo.DiaryMapPointVO;
import com.record.modules.diary.model.vo.DiaryVO;
import com.record.modules.diary.service.DiaryService;
import com.record.modules.location.service.LocationService;
import com.record.modules.recycle.service.RecycleBinService;
import com.record.modules.user.mapper.UserMapper;
import com.record.modules.user.model.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 日记服务实现。
 * 统一处理日记主表、附件、标签、点赞、评论和回收站逻辑。
 */
@Service
public class DiaryServiceImpl implements DiaryService {

    /** 足迹地图点位上限：超过后地图渲染明显卡顿，取最近 500 条足够覆盖常用范围。 */
    private static final int MAP_POINT_LIMIT = 500;

    /** 足迹页点位上限：前端做视野内聚合，2000 条足以覆盖个人足迹。 */
    private static final int FOOTPRINT_POINT_LIMIT = 2000;

    /** 每个点位回传给前端的图片张数（列表的缩略图墙够用，避免大 payload）。 */
    private static final int FOOTPRINT_IMAGE_LIMIT = 4;

    /** 相册弹窗一次最多取多少篇日记的摘要与图片。 */
    private static final int FOOTPRINT_DETAIL_LIMIT = 50;

    /** 足迹内容筛选值（与前端约定）。 */
    private static final String CONTENT_TYPE_IMAGE = "IMAGE";
    private static final String CONTENT_TYPE_VIDEO = "VIDEO";

    /** diary_media.media_type 的图片值（DB TINYINT，实体按 String 承接）。 */
    private static final String MEDIA_TYPE_IMAGE = "1";

    /** diary_media.media_type 的视频值。 */
    private static final String MEDIA_TYPE_VIDEO = "2";

    private final DiaryMapper diaryMapper;
    private final DiaryMediaMapper diaryMediaMapper;
    private final DiaryTagRelMapper diaryTagRelMapper;
    private final DiaryCommentMapper diaryCommentMapper;
    private final DiaryLikeMapper diaryLikeMapper;
    private final DictionaryCacheService dictionaryCache;
    private final RecycleBinService recycleBinService;
    private final LocationService locationService;
    private final UserMapper userMapper;

    public DiaryServiceImpl(DiaryMapper diaryMapper,
                            DiaryMediaMapper diaryMediaMapper,
                            DiaryTagRelMapper diaryTagRelMapper,
                            DiaryCommentMapper diaryCommentMapper,
                            DiaryLikeMapper diaryLikeMapper,
                            DictionaryCacheService dictionaryCache,
                            RecycleBinService recycleBinService,
                            LocationService locationService,
                            UserMapper userMapper) {
        this.diaryMapper = diaryMapper;
        this.diaryMediaMapper = diaryMediaMapper;
        this.diaryTagRelMapper = diaryTagRelMapper;
        this.diaryCommentMapper = diaryCommentMapper;
        this.diaryLikeMapper = diaryLikeMapper;
        this.dictionaryCache = dictionaryCache;
        this.recycleBinService = recycleBinService;
        this.locationService = locationService;
        this.userMapper = userMapper;
    }

    @Override
    @Transactional
    public DiaryVO create(Long userId, CreateDiaryRequest request) {
        Diary diary = new Diary();
        fillDiary(diary, userId, request);
        diary.setLikeCount(0);
        diary.setCommentCount(0);
        diaryMapper.insert(diary);
        replaceMediaAndTags(diary.getId(), request.getMediaList(), request.getTagIds());
        return detail(userId, diary.getId());
    }

    @Override
    @Transactional
    public DiaryVO update(Long userId, Long diaryId, UpdateDiaryRequest request) {
        Diary diary = requireOwnedDiary(userId, diaryId, false);
        fillDiary(diary, userId, request);
        diaryMapper.updateById(diary);
        replaceMediaAndTags(diaryId, request.getMediaList(), request.getTagIds());
        return detail(userId, diaryId);
    }

    @Override
    public Page<DiaryVO> list(Long userId, PageQuery pageQuery, VisibilityType visibility, Long tagId, String keyword) {
        LambdaQueryWrapper<Diary> wrapper = new LambdaQueryWrapper<Diary>()
                .isNull(Diary::getDeletedAt)
                .eq(visibility != null, Diary::getVisibility, visibility)
                .and(keyword != null && !keyword.isBlank(),
                        w -> w.like(Diary::getTitle, keyword).or().like(Diary::getContent, keyword))
                .orderByDesc(Diary::getRecordDate);
        // 管理员查看全量，普通用户只看自己的
        if (!AuthUtil.isAdmin()) {
            wrapper.eq(Diary::getAccountId, userId);
        }
        Page<Diary> page = diaryMapper.selectPage(pageQuery.toPage(), wrapper);

        List<Diary> diaryList = page.getRecords();
        if (diaryList.isEmpty()) {
            return new Page<>(pageQuery.getCurrent(), pageQuery.getSize(), 0);
        }

        // 批量加载关联数据，消除 N+1 查询
        List<Long> diaryIds = diaryList.stream().map(Diary::getId).toList();

        // 批量查 media: diaryId -> List<filePath>
        Map<Long, List<String>> mediaMap = diaryMediaMapper.selectList(
                        new LambdaQueryWrapper<DiaryMedia>()
                                .in(DiaryMedia::getDiaryId, diaryIds)
                                .orderByAsc(DiaryMedia::getSortOrder))
                .stream()
                .collect(Collectors.groupingBy(
                        DiaryMedia::getDiaryId,
                        Collectors.mapping(DiaryMedia::getFilePath, Collectors.toList())
                ));

        // 批量查 tag 关系: diaryId -> List<tagId>
        Map<Long, List<Long>> tagMap = diaryTagRelMapper.selectList(
                        new LambdaQueryWrapper<DiaryTagRel>()
                                .in(DiaryTagRel::getDiaryId, diaryIds))
                .stream()
                .collect(Collectors.groupingBy(
                        DiaryTagRel::getDiaryId,
                        Collectors.mapping(DiaryTagRel::getTagId, Collectors.toList())
                ));

        // 按日期降序排列，在内存中过滤 tag
        List<DiaryVO> records = diaryList.stream()
                .filter(item -> tagId == null || tagMap.getOrDefault(item.getId(), List.of()).contains(tagId))
                .map(item -> buildVO(item, mediaMap.getOrDefault(item.getId(), List.of()),
                        tagMap.getOrDefault(item.getId(), List.of())))
                .toList();

        Page<DiaryVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(records);
        return result;
    }

    @Override
    public DiaryVO detail(Long userId, Long diaryId) {
        Diary diary = requireOwnedDiary(userId, diaryId, false);
        incrementViewCount(diary);
        return buildVO(diary, dictionaryCache.getUserById(userId), userId);
    }

    @Override
    @Transactional
    public void delete(Long userId, Long diaryId) {
        Diary diary = requireOwnedDiary(userId, diaryId, false);
        diary.setDeletedAt(LocalDateTime.now());
        diaryMapper.updateById(diary);
        recycleBinService.add(userId, ResourceType.DIARY, diaryId);
    }

    @Override
    @Transactional
    public void restore(Long userId, Long diaryId) {
        Diary diary = requireOwnedDiary(userId, diaryId, true);
        diary.setDeletedAt(null);
        diaryMapper.updateById(diary);
        recycleBinService.removeByResource(ResourceType.DIARY, diaryId);
    }

    @Override
    @Transactional
    public void forceDelete(Long userId, Long diaryId) {
        requireOwnedDiary(userId, diaryId, true);
        diaryMediaMapper.delete(new LambdaQueryWrapper<DiaryMedia>().eq(DiaryMedia::getDiaryId, diaryId));
        diaryTagRelMapper.delete(new LambdaQueryWrapper<DiaryTagRel>().eq(DiaryTagRel::getDiaryId, diaryId));
        diaryCommentMapper.delete(new LambdaQueryWrapper<DiaryComment>().eq(DiaryComment::getDiaryId, diaryId));
        diaryLikeMapper.delete(new LambdaQueryWrapper<DiaryLike>().eq(DiaryLike::getDiaryId, diaryId));
        diaryMapper.deleteById(diaryId);
        recycleBinService.removeByResource(ResourceType.DIARY, diaryId);
    }

    @Override
    public List<DiaryVO> listByDate(Long userId, LocalDate date) {
        LambdaQueryWrapper<Diary> wrapper = new LambdaQueryWrapper<Diary>()
                .eq(Diary::getRecordDate, date)
                .isNull(Diary::getDeletedAt);
        if (!AuthUtil.isAdmin()) {
            wrapper.eq(Diary::getAccountId, userId);
        }
        List<Diary> diaryList = diaryMapper.selectList(wrapper);
        if (diaryList.isEmpty()) {
            return List.of();
        }

        // 批量加载 media/tag 数据，消除 N+1
        List<Long> diaryIds = diaryList.stream().map(Diary::getId).toList();
        Map<Long, List<String>> mediaMap = diaryMediaMapper.selectList(
                        new LambdaQueryWrapper<DiaryMedia>()
                                .in(DiaryMedia::getDiaryId, diaryIds)
                                .orderByAsc(DiaryMedia::getSortOrder))
                .stream()
                .collect(Collectors.groupingBy(
                        DiaryMedia::getDiaryId,
                        Collectors.mapping(DiaryMedia::getFilePath, Collectors.toList())
                ));
        Map<Long, List<Long>> tagMap = diaryTagRelMapper.selectList(
                        new LambdaQueryWrapper<DiaryTagRel>()
                                .in(DiaryTagRel::getDiaryId, diaryIds))
                .stream()
                .collect(Collectors.groupingBy(
                        DiaryTagRel::getDiaryId,
                        Collectors.mapping(DiaryTagRel::getTagId, Collectors.toList())
                ));

        return diaryList.stream()
                .map(item -> buildVO(item, mediaMap.getOrDefault(item.getId(), List.of()),
                        tagMap.getOrDefault(item.getId(), List.of())))
                .toList();
    }

    @Override
    public long countByUser(Long userId) {
        return diaryMapper.selectCount(new LambdaQueryWrapper<Diary>()
                .eq(Diary::getAccountId, userId)
                .isNull(Diary::getDeletedAt));
    }

    @Override
    public List<DiaryMapPointVO> mapPoints(Long userId, LocalDate startDate, LocalDate endDate) {
        // 上限保护：个人足迹点过多时地图渲染会卡，取最近 500 条足够覆盖常用范围
        LambdaQueryWrapper<Diary> wrapper = new LambdaQueryWrapper<Diary>()
                .eq(Diary::getAccountId, userId)
                .isNull(Diary::getDeletedAt)
                .isNotNull(Diary::getLatitude)
                .isNotNull(Diary::getLongitude)
                .ge(startDate != null, Diary::getRecordDate, startDate)
                .le(endDate != null, Diary::getRecordDate, endDate)
                .orderByDesc(Diary::getRecordDate)
                .last("LIMIT " + MAP_POINT_LIMIT);
        List<Diary> diaries = diaryMapper.selectList(wrapper);
        if (diaries.isEmpty()) {
            return List.of();
        }

        // 批量查封面，避免 N+1：只取图片类型（DB 存 1=IMAGE）、按 sortOrder 升序，取每篇第一张
        List<Long> diaryIds = diaries.stream().map(Diary::getId).toList();
        Map<Long, List<String>> mediaMap = diaryMediaMapper.selectList(
                        new LambdaQueryWrapper<DiaryMedia>()
                                .in(DiaryMedia::getDiaryId, diaryIds)
                                .eq(DiaryMedia::getMediaType, MEDIA_TYPE_IMAGE)
                                .orderByAsc(DiaryMedia::getSortOrder))
                .stream()
                .collect(Collectors.groupingBy(
                        DiaryMedia::getDiaryId,
                        Collectors.mapping(DiaryMedia::getFilePath, Collectors.toList())
                ));

        return diaries.stream()
                .map(diary -> {
                    List<String> media = mediaMap.getOrDefault(diary.getId(), List.of());
                    return DiaryMapPointVO.builder()
                            .id(diary.getId())
                            .title(diary.getTitle())
                            .recordDate(diary.getRecordDate())
                            .latitude(diary.getLatitude())
                            .longitude(diary.getLongitude())
                            .locationName(diary.getLocationName())
                            .city(diary.getCity())
                            .coverImage(media.isEmpty() ? null : media.get(0))
                            .build();
                })
                .toList();
    }

    @Override
    public DiaryFootprintVO footprint(Long userId, LocalDate startDate, LocalDate endDate,
                                      String province, String city, String contentType) {
        // 轻量投影：地图只要定位相关列，避免把 content 大文本拉回来
        List<Diary> located = diaryMapper.selectList(new LambdaQueryWrapper<Diary>()
                .select(Diary::getId, Diary::getTitle, Diary::getRecordDate, Diary::getLocationName,
                        Diary::getAddress, Diary::getProvince, Diary::getCity, Diary::getDistrict,
                        Diary::getLatitude, Diary::getLongitude, Diary::getLocationSourceType)
                .eq(Diary::getAccountId, userId)
                .isNull(Diary::getDeletedAt)
                .isNotNull(Diary::getLatitude)
                .isNotNull(Diary::getLongitude));

        // 全量口径：统计与筛选分面不随当前筛选变化，下拉选项才稳定
        Set<String> cityNames = new HashSet<>();
        Set<String> provinceNames = new LinkedHashSet<>();
        Set<String> placeKeys = new HashSet<>();
        Map<String, Integer> cityCountMap = new HashMap<>();
        Map<String, String> cityProvinceMap = new HashMap<>();
        for (Diary diary : located) {
            placeKeys.add(resolvePlaceKey(diary));
            String cityName = trimToEmpty(diary.getCity());
            if (!cityName.isEmpty()) {
                cityNames.add(cityName);
                cityCountMap.merge(cityName, 1, Integer::sum);
                cityProvinceMap.putIfAbsent(cityName, trimToEmpty(diary.getProvince()));
            }
            String provinceName = trimToEmpty(diary.getProvince());
            if (!provinceName.isEmpty()) {
                provinceNames.add(provinceName);
            }
        }

        // 筛选：日期闭区间 + 省/市精确匹配（值来自分面，按库内原样比对）
        List<Diary> candidates = located.stream()
                .filter(diary -> startDate == null || !diary.getRecordDate().isBefore(startDate))
                .filter(diary -> endDate == null || !diary.getRecordDate().isAfter(endDate))
                .filter(diary -> matchFacet(province, diary.getProvince()))
                .filter(diary -> matchFacet(city, diary.getCity()))
                .toList();

        // 一次批量查附件：内容筛选和列表缩略图都基于同一份数据
        Map<Long, List<DiaryMedia>> mediaMap = loadMediaForCandidates(candidates);

        String contentFilter = contentType == null ? "" : contentType.trim().toUpperCase(Locale.ROOT);
        List<Diary> filtered = candidates.stream()
                .filter(diary -> matchContent(contentFilter, mediaMap.getOrDefault(diary.getId(), List.of())))
                .sorted(Comparator.comparing(Diary::getRecordDate, Comparator.reverseOrder())
                        .thenComparing(Diary::getId, Comparator.reverseOrder()))
                .toList();
        int filteredCount = filtered.size();
        boolean truncated = filteredCount > FOOTPRINT_POINT_LIMIT;
        List<Diary> page = truncated ? filtered.subList(0, FOOTPRINT_POINT_LIMIT) : filtered;

        List<DiaryFootprintPointVO> points = page.stream()
                .map(diary -> buildFootprintPoint(diary, mediaMap.getOrDefault(diary.getId(), List.of())))
                .toList();

        List<DiaryFootprintCityVO> cities = cityNames.stream()
                .sorted(Comparator.comparingInt((String name) -> cityCountMap.getOrDefault(name, 0)).reversed()
                        .thenComparing(Comparator.naturalOrder()))
                .map(name -> DiaryFootprintCityVO.builder()
                        .name(name)
                        .province(cityProvinceMap.get(name))
                        .count(cityCountMap.getOrDefault(name, 0))
                        .build())
                .toList();

        return DiaryFootprintVO.builder()
                .stats(DiaryFootprintStatsVO.builder()
                        .locatedCount(located.size())
                        .cityCount(cityNames.size())
                        .placeCount(placeKeys.size())
                        .filteredCount(filteredCount)
                        .build())
                .provinces(provinceNames.stream().sorted().toList())
                .cities(cities)
                .truncated(truncated)
                .points(points)
                .build();
    }

    @Override
    public List<DiaryFootprintDetailVO> footprintDetails(Long userId, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<Long> diaryIds = ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .limit(FOOTPRINT_DETAIL_LIMIT)
                .toList();
        if (diaryIds.isEmpty()) {
            return List.of();
        }

        // 摘要走库内 LEFT() 截断；查不到 id（别人的或已删除）直接不返回
        Map<Long, String> excerptMap = new HashMap<>();
        for (Map<String, Object> row : diaryMapper.selectExcerpts(userId, diaryIds)) {
            Long id = ((Number) row.get("id")).longValue();
            Object excerpt = row.get("excerpt");
            excerptMap.put(id, excerpt == null ? "" : excerpt.toString());
        }

        Map<Long, List<String>> imageMap = diaryMediaMapper.selectList(new LambdaQueryWrapper<DiaryMedia>()
                        .select(DiaryMedia::getDiaryId, DiaryMedia::getFilePath, DiaryMedia::getSortOrder)
                        .in(DiaryMedia::getDiaryId, diaryIds)
                        .eq(DiaryMedia::getMediaType, MEDIA_TYPE_IMAGE)
                        .orderByAsc(DiaryMedia::getSortOrder))
                .stream()
                .collect(Collectors.groupingBy(
                        DiaryMedia::getDiaryId,
                        Collectors.mapping(DiaryMedia::getFilePath, Collectors.toList())
                ));

        return diaryIds.stream()
                .filter(excerptMap::containsKey)
                .map(id -> DiaryFootprintDetailVO.builder()
                        .id(id)
                        .excerpt(excerptMap.get(id))
                        .images(imageMap.getOrDefault(id, List.of()))
                        .build())
                .toList();
    }

    /**
     * 批量查候选日记的附件（只取必要列），sortOrder 升序，分组后保持顺序。
     */
    private Map<Long, List<DiaryMedia>> loadMediaForCandidates(List<Diary> candidates) {
        if (candidates.isEmpty()) {
            return Map.of();
        }
        List<Long> diaryIds = candidates.stream().map(Diary::getId).toList();
        return diaryMediaMapper.selectList(new LambdaQueryWrapper<DiaryMedia>()
                        .select(DiaryMedia::getDiaryId, DiaryMedia::getMediaType,
                                DiaryMedia::getFilePath, DiaryMedia::getSortOrder)
                        .in(DiaryMedia::getDiaryId, diaryIds)
                        .orderByAsc(DiaryMedia::getSortOrder))
                .stream()
                .collect(Collectors.groupingBy(DiaryMedia::getDiaryId));
    }

    private DiaryFootprintPointVO buildFootprintPoint(Diary diary, List<DiaryMedia> mediaList) {
        List<String> images = mediaList.stream()
                .filter(media -> MEDIA_TYPE_IMAGE.equals(media.getMediaType()))
                .map(DiaryMedia::getFilePath)
                .limit(FOOTPRINT_IMAGE_LIMIT)
                .toList();
        int imageCount = (int) mediaList.stream()
                .filter(media -> MEDIA_TYPE_IMAGE.equals(media.getMediaType()))
                .count();
        int videoCount = (int) mediaList.stream()
                .filter(media -> MEDIA_TYPE_VIDEO.equals(media.getMediaType()))
                .count();

        return DiaryFootprintPointVO.builder()
                .id(diary.getId())
                .title(diary.getTitle())
                .recordDate(diary.getRecordDate())
                .latitude(diary.getLatitude())
                .longitude(diary.getLongitude())
                .locationSourceType(diary.getLocationSourceType() == null
                        ? null : diary.getLocationSourceType().getCode())
                .locationName(diary.getLocationName())
                .address(diary.getAddress())
                .province(diary.getProvince())
                .city(diary.getCity())
                .district(diary.getDistrict())
                .placeKey(resolvePlaceKey(diary))
                .coverImage(images.isEmpty() ? null : images.get(0))
                .images(images)
                .imageCount(imageCount)
                .videoCount(videoCount)
                .build();
    }

    /**
     * 足迹地点归一化键。规则刻意保守——宁可多拆一个地点，也不把两个不同地点并成一个：
     * 1) 有地点名：城市 + 地点名 + 约 370m 的坐标网格（floor(坐标*300)）；
     * 2) 无地点名：直接用 6 位小数坐标，不按距离合并。
     */
    private static String resolvePlaceKey(Diary diary) {
        double latitude = diary.getLatitude() == null ? 0D : diary.getLatitude();
        double longitude = diary.getLongitude() == null ? 0D : diary.getLongitude();
        String name = trimToEmpty(diary.getLocationName()).toLowerCase(Locale.ROOT);
        if (name.isEmpty()) {
            return String.format(Locale.ROOT, "%.6f,%.6f", latitude, longitude);
        }
        long latCell = (long) Math.floor(latitude * 300);
        long lngCell = (long) Math.floor(longitude * 300);
        return trimToEmpty(diary.getCity()).toLowerCase(Locale.ROOT)
                + "|" + name + "|" + latCell + "," + lngCell;
    }

    private static boolean matchContent(String contentFilter, List<DiaryMedia> mediaList) {
        if (CONTENT_TYPE_IMAGE.equals(contentFilter)) {
            return mediaList.stream().anyMatch(media -> MEDIA_TYPE_IMAGE.equals(media.getMediaType()));
        }
        if (CONTENT_TYPE_VIDEO.equals(contentFilter)) {
            return mediaList.stream().anyMatch(media -> MEDIA_TYPE_VIDEO.equals(media.getMediaType()));
        }
        return true;
    }

    private static boolean matchFacet(String facet, String value) {
        return facet == null || facet.isBlank() || facet.trim().equals(trimToEmpty(value));
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    @Override
    public Map<LocalDate, Long> countByDateRange(Long userId, LocalDate start, LocalDate end) {
        List<Map<String, Object>> rows = diaryMapper.countByDateRange(userId, start, end);
        Map<LocalDate, Long> result = new HashMap<>();
        for (Map<String, Object> row : rows) {
            LocalDate date = toLocalDate(row.get("date"));
            Long cnt = ((Number) row.get("cnt")).longValue();
            result.put(date, cnt);
        }
        return result;
    }

    private static LocalDate toLocalDate(Object value) {
        if (value instanceof java.sql.Date sd) return sd.toLocalDate();
        if (value instanceof LocalDate ld) return ld;
        throw new IllegalArgumentException("Cannot convert to LocalDate: " + value);
    }

    @Override
    public Page<DiaryVO> hall(PageQuery pageQuery) {
        LambdaQueryWrapper<Diary> wrapper = new LambdaQueryWrapper<Diary>()
                .isNull(Diary::getDeletedAt)
                .eq(Diary::getVisibility, VisibilityType.PUBLIC)
                .orderByDesc(Diary::getCreatedAt);
        Page<Diary> page = diaryMapper.selectPage(pageQuery.toPage(), wrapper);

        List<Diary> diaryList = page.getRecords();
        if (diaryList.isEmpty()) {
            return new Page<>(pageQuery.getCurrent(), pageQuery.getSize(), 0);
        }

        List<Long> diaryIds = diaryList.stream().map(Diary::getId).toList();

        Map<Long, List<String>> mediaMap = diaryMediaMapper.selectList(
                        new LambdaQueryWrapper<DiaryMedia>()
                                .in(DiaryMedia::getDiaryId, diaryIds)
                                .orderByAsc(DiaryMedia::getSortOrder))
                .stream()
                .collect(Collectors.groupingBy(
                        DiaryMedia::getDiaryId,
                        Collectors.mapping(DiaryMedia::getFilePath, Collectors.toList())
                ));

        Map<Long, List<Long>> tagMap = diaryTagRelMapper.selectList(
                        new LambdaQueryWrapper<DiaryTagRel>()
                                .in(DiaryTagRel::getDiaryId, diaryIds))
                .stream()
                .collect(Collectors.groupingBy(
                        DiaryTagRel::getDiaryId,
                        Collectors.mapping(DiaryTagRel::getTagId, Collectors.toList())
                ));

        List<DiaryVO> records = diaryList.stream()
                .map(item -> buildVO(item, mediaMap.getOrDefault(item.getId(), List.of()),
                        tagMap.getOrDefault(item.getId(), List.of())))
                .toList();

        Page<DiaryVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(records);
        return result;
    }

    @Override
    public Page<DiaryVO> publicListByUser(Long userId, PageQuery pageQuery) {
        LambdaQueryWrapper<Diary> wrapper = new LambdaQueryWrapper<Diary>()
                .isNull(Diary::getDeletedAt)
                .eq(Diary::getAccountId, userId)
                .eq(Diary::getVisibility, VisibilityType.PUBLIC)
                .orderByDesc(Diary::getRecordDate);
        Page<Diary> page = diaryMapper.selectPage(pageQuery.toPage(), wrapper);

        List<Diary> diaryList = page.getRecords();
        if (diaryList.isEmpty()) {
            return new Page<>(pageQuery.getCurrent(), pageQuery.getSize(), 0);
        }

        List<Long> diaryIds = diaryList.stream().map(Diary::getId).toList();

        Map<Long, List<String>> mediaMap = diaryMediaMapper.selectList(
                        new LambdaQueryWrapper<DiaryMedia>()
                                .in(DiaryMedia::getDiaryId, diaryIds)
                                .orderByAsc(DiaryMedia::getSortOrder))
                .stream()
                .collect(Collectors.groupingBy(
                        DiaryMedia::getDiaryId,
                        Collectors.mapping(DiaryMedia::getFilePath, Collectors.toList())
                ));

        Map<Long, List<Long>> tagMap = diaryTagRelMapper.selectList(
                        new LambdaQueryWrapper<DiaryTagRel>()
                                .in(DiaryTagRel::getDiaryId, diaryIds))
                .stream()
                .collect(Collectors.groupingBy(
                        DiaryTagRel::getDiaryId,
                        Collectors.mapping(DiaryTagRel::getTagId, Collectors.toList())
                ));

        List<DiaryVO> records = diaryList.stream()
                .map(item -> buildVO(item, mediaMap.getOrDefault(item.getId(), List.of()),
                        tagMap.getOrDefault(item.getId(), List.of())))
                .toList();

        Page<DiaryVO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(records);
        return result;
    }

    @Override
    public DiaryVO publicDetail(Long diaryId) {
        Diary diary = diaryMapper.selectById(diaryId);
        if (diary == null || diary.getDeletedAt() != null) {
            throw new DiaryException("日记不存在");
        }
        if (diary.getVisibility() != VisibilityType.PUBLIC) {
            throw new DiaryException("该日记不是公开日记，无法查看");
        }
        incrementViewCount(diary);
        // 公开详情可能游客浏览（AccountContext 无值）：viewerId 为 null 时 liked 置 false
        return buildVO(diary, dictionaryCache.getUserById(diary.getAccountId()), AccountContext.getAccountId());
    }

    @Override
    public long countPublicByUser(Long userId) {
        return diaryMapper.selectCount(new LambdaQueryWrapper<Diary>()
                .eq(Diary::getAccountId, userId)
                .eq(Diary::getVisibility, VisibilityType.PUBLIC)
                .isNull(Diary::getDeletedAt));
    }

    @Override
    @Transactional
    public void toggleLike(Long userId, Long diaryId) {
        Diary diary = requireAccessibleDiary(diaryId);
        DiaryLike existed = diaryLikeMapper.selectOne(new LambdaQueryWrapper<DiaryLike>()
                .eq(DiaryLike::getDiaryId, diaryId)
                .eq(DiaryLike::getAccountId, userId));
        int likeCount = diary.getLikeCount() == null ? 0 : diary.getLikeCount();

        // 已点赞则取消，否则新增点赞。
        if (existed == null) {
            DiaryLike like = new DiaryLike();
            like.setDiaryId(diaryId);
            like.setAccountId(userId);
            diaryLikeMapper.insert(like);
            diary.setLikeCount(likeCount + 1);
        } else {
            diaryLikeMapper.deleteById(existed.getId());
            diary.setLikeCount(Math.max(likeCount - 1, 0));
        }
        diaryMapper.updateById(diary);
    }

    @Override
    @Transactional
    public void comment(Long userId, Long diaryId, DiaryCommentRequest request) {
        Diary diary = requireAccessibleDiary(diaryId);
        Long parentId = request.getParentId();
        if (parentId != null) {
            DiaryComment parentComment = diaryCommentMapper.selectById(parentId);
            if (parentComment == null || !parentComment.getDiaryId().equals(diaryId)) {
                throw new DiaryException("父评论不存在或不属于当前日记");
            }
        }

        DiaryComment comment = new DiaryComment();
        comment.setDiaryId(diaryId);
        comment.setAccountId(userId);
        comment.setParentId(parentId);
        comment.setContent(request.getContent());
        diaryCommentMapper.insert(comment);

        diary.setCommentCount((diary.getCommentCount() == null ? 0 : diary.getCommentCount()) + 1);
        diaryMapper.updateById(diary);
    }

    @Override
    @Transactional
    public void deleteComment(Long userId, Long commentId) {
        DiaryComment comment = diaryCommentMapper.selectById(commentId);
        if (comment == null) {
            throw new DiaryException("评论不存在");
        }
        // 权限：评论发布者本人 或 日记贴主 可删
        Diary diary = diaryMapper.selectById(comment.getDiaryId());
        boolean isCommentAuthor = comment.getAccountId().equals(userId);
        boolean isDiaryOwner = diary != null && diary.getAccountId().equals(userId);
        if (!isCommentAuthor && !isDiaryOwner) {
            throw new DiaryException("没有权限删除该评论");
        }
        diaryCommentMapper.deleteById(commentId);
        // 更新日记评论计数
        if (diary != null) {
            int count = diary.getCommentCount() == null ? 0 : diary.getCommentCount();
            diary.setCommentCount(Math.max(count - 1, 0));
            diaryMapper.updateById(diary);
        }
    }

    @Override
    public PageResult<DiaryCommentVO> comments(Long userId, Long diaryId, int page, int size) {
        requireAccessibleDiary(diaryId);
        Page<DiaryComment> pageResult = diaryCommentMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<DiaryComment>()
                        .eq(DiaryComment::getDiaryId, diaryId)
                        .orderByAsc(DiaryComment::getCreatedAt)
                        .orderByAsc(DiaryComment::getId));

        List<DiaryComment> comments = pageResult.getRecords();
        if (comments.isEmpty()) {
            PageResult<DiaryCommentVO> empty = new PageResult<>();
            empty.setList(List.of());
            empty.setTotal(pageResult.getTotal());
            empty.setPageNum(pageResult.getCurrent());
            empty.setPageSize(pageResult.getSize());
            return empty;
        }

        List<Long> userIds = comments.stream().map(DiaryComment::getAccountId).distinct().toList();
        Map<Long, User> userMap = userIds.isEmpty() ? Map.of() :
                userMapper.selectBatchIds(userIds).stream()
                        .collect(Collectors.toMap(User::getId, u -> u, (a, b) -> a));

        List<DiaryCommentVO> vos = comments.stream()
                .map(item -> {
                    User u = userMap.get(item.getAccountId());
                    return DiaryCommentVO.builder()
                            .id(item.getId())
                            .diaryId(item.getDiaryId())
                            .userId(item.getAccountId())
                            .parentId(item.getParentId())
                            .content(item.getContent())
                            .nickname(u != null ? u.getNickname() : "匿名")
                            .avatarPath(u != null ? u.getAvatarPath() : null)
                            .createdAt(item.getCreatedAt())
                            .build();
                })
                .toList();

        PageResult<DiaryCommentVO> result = new PageResult<>();
        result.setList(vos);
        result.setTotal(pageResult.getTotal());
        result.setPageNum(pageResult.getCurrent());
        result.setPageSize(pageResult.getSize());
        return result;
    }

    /**
     * 将请求体字段写入日记实体。
     * 如果前端只传经纬度，服务端会兜底补齐结构化地址。
     */
    private void fillDiary(Diary diary, Long userId, CreateDiaryRequest request) {
        diary.setAccountId(userId);
        diary.setTitle(request.getTitle());
        diary.setContent(request.getContent());
        diary.setRecordDate(request.getRecordDate());
        diary.setWeather(request.getWeather());
        diary.setMood(request.getMood());
        diary.setVisibility(request.getVisibility());
        DiaryLocationDTO location = request.getLocation();
        if (location != null) {
            diary.setLocationName(location.getLocationName());
            diary.setAddress(location.getAddress());
            diary.setProvince(location.getProvince());
            diary.setCity(location.getCity());
            diary.setDistrict(location.getDistrict());
            diary.setLatitude(location.getLatitude());
            diary.setLongitude(location.getLongitude());
            diary.setLocationSourceType(location.getSourceType());

            boolean needGeoFill =
                    (location.getAddress() == null || location.getAddress().isBlank())
                            || (location.getProvince() == null || location.getProvince().isBlank())
                            || (location.getCity() == null || location.getCity().isBlank())
                            || (location.getDistrict() == null || location.getDistrict().isBlank());

            if (needGeoFill && location.getLatitude() != null && location.getLongitude() != null) {
                try {
                    var geo = locationService.reverseGeocode(location.getLatitude(), location.getLongitude());
                    if (diary.getAddress() == null || diary.getAddress().isBlank()) {
                        diary.setAddress(geo.getAddress());
                    }
                    if (diary.getProvince() == null || diary.getProvince().isBlank()) {
                        diary.setProvince(geo.getProvince());
                    }
                    if (diary.getCity() == null || diary.getCity().isBlank()) {
                        diary.setCity(geo.getCity());
                    }
                    if (diary.getDistrict() == null || diary.getDistrict().isBlank()) {
                        diary.setDistrict(geo.getDistrict());
                    }
                } catch (RuntimeException ignored) {
                    // 地图服务只用于补全地址信息，不应阻断日记保存主流程。
                }
            }
        }
    }

    /**
     * 用全量覆盖的方式更新附件和标签关系。
     */
    private void replaceMediaAndTags(Long diaryId, List<DiaryMediaDTO> mediaList, List<Long> tagIds) {
        diaryMediaMapper.delete(new LambdaQueryWrapper<DiaryMedia>().eq(DiaryMedia::getDiaryId, diaryId));
        diaryTagRelMapper.delete(new LambdaQueryWrapper<DiaryTagRel>().eq(DiaryTagRel::getDiaryId, diaryId));

        if (mediaList != null) {
            for (DiaryMediaDTO media : mediaList) {
                DiaryMedia entity = new DiaryMedia();
                entity.setDiaryId(diaryId);
                entity.setMediaType(media.getMediaType());
                entity.setFilePath(media.getFilePath());
                entity.setSortOrder(media.getSortOrder());
                diaryMediaMapper.insert(entity);
            }
        }

        if (tagIds != null) {
            for (Long tagId : tagIds) {
                DiaryTagRel rel = new DiaryTagRel();
                rel.setDiaryId(diaryId);
                rel.setTagId(tagId);
                diaryTagRelMapper.insert(rel);
            }
        }
    }

    /**
     * 校验日记是否存在、是否归当前用户所有，以及是否允许读取已删除数据。
     */
    private Diary requireOwnedDiary(Long userId, Long diaryId, boolean includeDeleted) {
        Diary diary = diaryMapper.selectById(diaryId);
        if (diary == null) {
            throw new DiaryException("日记不存在");
        }
        // 管理员可操作任意日记
        if (AuthUtil.isAdmin()) {
            return diary;
        }
        if (!diary.getAccountId().equals(userId) || (!includeDeleted && diary.getDeletedAt() != null)) {
            throw new DiaryException("日记不存在或无权限访问");
        }
        return diary;
    }

    /**
     * 校验日记是否可被当前用户访问（自己的日记或公开日记）。
     * 用于点赞、评论等互动操作，允许对公开日记进行互动。
     */
    private Diary requireAccessibleDiary(Long diaryId) {
        Diary diary = diaryMapper.selectById(diaryId);
        if (diary == null || diary.getDeletedAt() != null) {
            throw new DiaryException("日记不存在");
        }
        if (AuthUtil.isAdmin()) {
            return diary;
        }
        Long currentUserId = UserContext.getUserId();
        if (!diary.getAccountId().equals(currentUserId) && diary.getVisibility() != VisibilityType.PUBLIC) {
            throw new DiaryException("日记不存在或无权限访问");
        }
        return diary;
    }

    /**
     * 组装前端需要的日记详情对象（批量模式，接收预加载的 media/tag 数据）。
     * 用于 list() 分页查询，避免逐条查询 N+1。
     */
    /**
     * 浏览次数 +1。
     */
    private void incrementViewCount(Diary diary) {
        int count = diary.getViewCount() == null ? 0 : diary.getViewCount();
        diary.setViewCount(count + 1);
        diaryMapper.updateById(diary);
    }

    private DiaryVO buildVO(Diary diary, List<String> preloadedMediaPaths, List<Long> preloadedTagIds) {
        User user = dictionaryCache.getUserById(diary.getAccountId());
        return DiaryVO.builder()
                .id(diary.getId())
                .authorId(diary.getAccountId())
                .authorNickname(user != null ? user.getNickname() : null)
                .authorAvatar(user != null ? user.getAvatarPath() : null)
                .title(diary.getTitle())
                .content(diary.getContent())
                .recordDate(diary.getRecordDate())
                .weather(diary.getWeather())
                .mood(diary.getMood())
                .visibility(diary.getVisibility())
                .locationName(diary.getLocationName())
                .address(diary.getAddress())
                .province(diary.getProvince())
                .city(diary.getCity())
                .district(diary.getDistrict())
                .latitude(diary.getLatitude())
                .longitude(diary.getLongitude())
                .locationSourceType(diary.getLocationSourceType())
                .likeCount(diary.getLikeCount())
                .commentCount(diary.getCommentCount())
                .viewCount(diary.getViewCount())
                .mediaPaths(preloadedMediaPaths)
                .tagIds(preloadedTagIds)
                .ageLabel(buildAgeLabel(user, diary.getRecordDate()))
                .build();
    }

    /**
     * 组装前端需要的日记详情对象（单篇模式，逐条查关联数据）。
     * 仅在 detail / create / update 等单日记操作中使用，不会产生 N+1。
     *
     * @param viewerId 当前浏览者账号 ID，可为 null（游客）；非 null 时回填 liked 点赞状态
     */
    private DiaryVO buildVO(Diary diary, User user, Long viewerId) {
        List<String> mediaPaths = diaryMediaMapper.selectList(new LambdaQueryWrapper<DiaryMedia>()
                        .eq(DiaryMedia::getDiaryId, diary.getId())
                        .orderByAsc(DiaryMedia::getSortOrder))
                .stream()
                .map(DiaryMedia::getFilePath)
                .toList();
        List<Long> tagIds = diaryTagRelMapper.selectList(new LambdaQueryWrapper<DiaryTagRel>()
                        .eq(DiaryTagRel::getDiaryId, diary.getId()))
                .stream()
                .map(DiaryTagRel::getTagId)
                .toList();
        Boolean liked = viewerId == null ? Boolean.FALSE
                : diaryLikeMapper.selectCount(new LambdaQueryWrapper<DiaryLike>()
                        .eq(DiaryLike::getDiaryId, diary.getId())
                        .eq(DiaryLike::getAccountId, viewerId)) > 0;

        return DiaryVO.builder()
                .id(diary.getId())
                .authorId(diary.getAccountId())
                .authorNickname(user != null ? user.getNickname() : null)
                .authorAvatar(user != null ? user.getAvatarPath() : null)
                .title(diary.getTitle())
                .content(diary.getContent())
                .recordDate(diary.getRecordDate())
                .weather(diary.getWeather())
                .mood(diary.getMood())
                .visibility(diary.getVisibility())
                .locationName(diary.getLocationName())
                .address(diary.getAddress())
                .province(diary.getProvince())
                .city(diary.getCity())
                .district(diary.getDistrict())
                .latitude(diary.getLatitude())
                .longitude(diary.getLongitude())
                .locationSourceType(diary.getLocationSourceType())
                .likeCount(diary.getLikeCount())
                .liked(liked)
                .commentCount(diary.getCommentCount())
                .viewCount(diary.getViewCount())
                .mediaPaths(mediaPaths)
                .tagIds(tagIds)
                .ageLabel(buildAgeLabel(user, diary.getRecordDate()))
                .build();
    }

    /**
     * 计算“记于 22 岁 1 月 10 天”这类年龄文案。
     */
    private String buildAgeLabel(User user, LocalDate recordDate) {
        if (user == null || user.getBirthday() == null || recordDate == null || user.getBirthday().isAfter(recordDate)) {
            return null;
        }
        Period period = Period.between(user.getBirthday(), recordDate);
        return "记于" + period.getYears() + "岁" + period.getMonths() + "月" + period.getDays() + "天";
    }
}
