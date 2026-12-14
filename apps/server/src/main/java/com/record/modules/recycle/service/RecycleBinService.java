package com.record.modules.recycle.service;

import com.record.modules.comment.model.TargetType;
import com.record.modules.recycle.model.entity.RecycleBinRecord;
import com.record.modules.recycle.model.vo.RecycleBinItemVO;

import java.util.List;

public interface RecycleBinService {
    void add(Long userId, Integer targetType, Long targetId);
    List<RecycleBinItemVO> list(Long userId);
    RecycleBinRecord getOwnedRecord(Long userId, Long recycleId);
    void removeByResource(Integer targetType, Long targetId);
    void restore(Long userId, Long recycleId);
    void forceDelete(Long userId, Long recycleId);
    void purgeExpired();
}

