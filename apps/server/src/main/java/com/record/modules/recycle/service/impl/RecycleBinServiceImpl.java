package com.record.modules.recycle.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.modules.comment.model.TargetType;
import com.record.modules.diary.mapper.DiaryMapper;
import com.record.modules.diary.model.entity.Diary;
import com.record.modules.recycle.mapper.RecycleBinRecordMapper;
import com.record.modules.recycle.model.entity.RecycleBinRecord;
import com.record.modules.recycle.model.vo.RecycleBinItemVO;
import com.record.modules.recycle.service.RecycleBinService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class RecycleBinServiceImpl implements RecycleBinService {

    private final RecycleBinRecordMapper recycleBinRecordMapper;
    private final DiaryMapper diaryMapper;

    public RecycleBinServiceImpl(RecycleBinRecordMapper recycleBinRecordMapper,
                                 DiaryMapper diaryMapper) {
        this.recycleBinRecordMapper = recycleBinRecordMapper;
        this.diaryMapper = diaryMapper;
    }

    @Override
    public void add(Long userId, Integer targetType, Long targetId) {
        RecycleBinRecord record = new RecycleBinRecord();
        record.setAccountId(userId);
        record.setTargetType(targetType);
        record.setTargetId(targetId);
        record.setDeletedAt(LocalDateTime.now());
        record.setExpireAt(LocalDateTime.now().plusDays(15));
        recycleBinRecordMapper.insert(record);
    }

    @Override
    public List<RecycleBinItemVO> list(Long userId) {
        List<RecycleBinRecord> records = recycleBinRecordMapper.selectList(new LambdaQueryWrapper<RecycleBinRecord>()
                .eq(RecycleBinRecord::getAccountId, userId)
                .orderByDesc(RecycleBinRecord::getDeletedAt));

        List<Long> diaryIds = records.stream()
                .filter(item -> TargetType.DIARY == item.getTargetType())
                .map(RecycleBinRecord::getTargetId)
                .toList();

        Map<Long, Diary> diaryMap = diaryIds.isEmpty()
                ? Map.of()
                : diaryMapper.selectBatchIds(diaryIds).stream()
                .collect(Collectors.toMap(Diary::getId, Function.identity()));

        return records.stream()
                .map(item -> buildItem(item, diaryMap))
                .toList();
    }

    @Override
    public RecycleBinRecord getOwnedRecord(Long userId, Long recycleId) {
        return recycleBinRecordMapper.selectOne(new LambdaQueryWrapper<RecycleBinRecord>()
                .eq(RecycleBinRecord::getId, recycleId)
                .eq(RecycleBinRecord::getAccountId, userId));
    }

    @Override
    public void removeByResource(Integer targetType, Long targetId) {
        recycleBinRecordMapper.delete(new LambdaQueryWrapper<RecycleBinRecord>()
                .eq(RecycleBinRecord::getTargetType, targetType)
                .eq(RecycleBinRecord::getTargetId, targetId));
    }

    @Override
    public void restore(Long userId, Long recycleId) {
        recycleBinRecordMapper.delete(new LambdaQueryWrapper<RecycleBinRecord>()
                .eq(RecycleBinRecord::getId, recycleId)
                .eq(RecycleBinRecord::getAccountId, userId));
    }

    @Override
    public void forceDelete(Long userId, Long recycleId) {
        recycleBinRecordMapper.delete(new LambdaQueryWrapper<RecycleBinRecord>()
                .eq(RecycleBinRecord::getId, recycleId)
                .eq(RecycleBinRecord::getAccountId, userId));
    }

    @Override
    public void purgeExpired() {
        recycleBinRecordMapper.delete(new LambdaQueryWrapper<RecycleBinRecord>()
                .lt(RecycleBinRecord::getExpireAt, LocalDateTime.now()));
    }

    private RecycleBinItemVO buildItem(RecycleBinRecord item,
                                       Map<Long, Diary> diaryMap) {
        String title = null;
        String subtitle = null;

        if (item.getTargetType() != null && TargetType.DIARY == item.getTargetType()) {
            Diary diary = diaryMap.get(item.getTargetId());
            if (diary != null) {
                title = diary.getTitle();
                subtitle = diary.getRecordDate() != null ? diary.getRecordDate().toString() : null;
            }
        }

        return RecycleBinItemVO.builder()
                .id(item.getId())
                .targetType(item.getTargetType())
                .targetId(item.getTargetId())
                .deletedAt(item.getDeletedAt())
                .expireAt(item.getExpireAt())
                .title(title)
                .subtitle(subtitle)
                .build();
    }
}
