package com.record.modules.comment.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.modules.comment.mapper.LikeMapper;
import com.record.modules.comment.model.entity.Like;
import com.record.modules.comment.service.LikeService;
import com.record.common.util.ClientInfo;
import org.springframework.stereotype.Service;

/**
 * 通用点赞服务实现。同一账号对同一目标只允许点赞一次。
 */
@Service
public class LikeServiceImpl implements LikeService {

    private final LikeMapper likeMapper;

    public LikeServiceImpl(LikeMapper likeMapper) {
        this.likeMapper = likeMapper;
    }

    @Override
    public boolean toggle(int targetType, Long targetId, Long accountId, ClientInfo client) {
        Like existed = likeMapper.selectOne(new LambdaQueryWrapper<Like>()
                .eq(Like::getTargetType, targetType)
                .eq(Like::getTargetId, targetId)
                .eq(Like::getAccountId, accountId));
        if (existed != null) {
            likeMapper.deleteById(existed.getId());
            return false;
        }
        Like like = new Like();
        like.setTargetType(targetType);
        like.setTargetId(targetId);
        like.setAccountId(accountId);
        if (client != null) {
            like.setIp(client.ip());
            like.setPlatform(client.platform());
        }
        likeMapper.insert(like);
        return true;
    }

    @Override
    public boolean isLiked(int targetType, Long targetId, Long accountId) {
        if (accountId == null) {
            return false;
        }
        return likeMapper.selectCount(new LambdaQueryWrapper<Like>()
                .eq(Like::getTargetType, targetType)
                .eq(Like::getTargetId, targetId)
                .eq(Like::getAccountId, accountId)) > 0;
    }

    @Override
    public long count(int targetType, Long targetId) {
        return likeMapper.selectCount(new LambdaQueryWrapper<Like>()
                .eq(Like::getTargetType, targetType)
                .eq(Like::getTargetId, targetId));
    }

    @Override
    public void deleteByTarget(int targetType, Long targetId) {
        likeMapper.delete(new LambdaQueryWrapper<Like>()
                .eq(Like::getTargetType, targetType)
                .eq(Like::getTargetId, targetId));
    }
}
