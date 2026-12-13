package com.record.modules.comment.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.record.common.exception.CommentException;
import com.record.common.model.PageResult;
import com.record.common.util.ClientInfo;
import com.record.modules.comment.mapper.CommentMapper;
import com.record.modules.comment.model.dto.CommentCreateRequest;
import com.record.modules.comment.model.entity.Comment;
import com.record.modules.comment.model.vo.CommentVO;
import com.record.modules.comment.service.CommentService;
import com.record.modules.user.mapper.UserMapper;
import com.record.modules.user.model.entity.User;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 通用评论服务实现。
 * 负责楼中楼（rootId / parentId / replyAccountId）、来源信息落库与软删除。
 */
@Service
public class CommentServiceImpl implements CommentService {

    private final CommentMapper commentMapper;
    private final UserMapper userMapper;

    public CommentServiceImpl(CommentMapper commentMapper, UserMapper userMapper) {
        this.commentMapper = commentMapper;
        this.userMapper = userMapper;
    }

    @Override
    public Comment add(int targetType, Long targetId, Long accountId,
                       CommentCreateRequest request, ClientInfo client) {
        Comment parent = null;
        Long parentId = request.getParentId();
        if (parentId != null) {
            parent = commentMapper.selectById(parentId);
            if (parent == null || parent.getDeletedAt() != null
                    || !parent.getTargetType().equals(targetType)
                    || !parent.getTargetId().equals(targetId)) {
                throw new CommentException("父评论不存在或不属于当前内容");
            }
        }

        Comment comment = new Comment();
        comment.setTargetType(targetType);
        comment.setTargetId(targetId);
        comment.setAccountId(accountId);
        comment.setContent(request.getContent());
        comment.setLikeCount(0);
        comment.setStatus(1);
        if (parent != null) {
            comment.setParentId(parent.getId());
            comment.setRootId(parent.getRootId() != null ? parent.getRootId() : parent.getId());
            comment.setReplyAccountId(parent.getAccountId());
        }
        if (client != null) {
            comment.setIp(client.ip());
            comment.setDevice(client.ua());
            comment.setPlatform(client.platform());
        }
        commentMapper.insert(comment);
        return comment;
    }

    @Override
    public Comment findById(Long commentId) {
        Comment comment = commentMapper.selectById(commentId);
        if (comment == null || comment.getDeletedAt() != null) {
            throw new CommentException("评论不存在");
        }
        return comment;
    }

    @Override
    public void delete(Long commentId) {
        Comment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            throw new CommentException("评论不存在");
        }
        Comment update = new Comment();
        update.setId(commentId);
        update.setDeletedAt(LocalDateTime.now());
        commentMapper.updateById(update);
    }

    @Override
    public void deleteByTarget(int targetType, Long targetId) {
        commentMapper.delete(new LambdaQueryWrapper<Comment>()
                .eq(Comment::getTargetType, targetType)
                .eq(Comment::getTargetId, targetId));
    }

    @Override
    public PageResult<CommentVO> list(int targetType, Long targetId, int page, int size) {
        Page<Comment> pageResult = commentMapper.selectPage(
                new Page<>(page, size),
                new LambdaQueryWrapper<Comment>()
                        .eq(Comment::getTargetType, targetType)
                        .eq(Comment::getTargetId, targetId)
                        .isNull(Comment::getDeletedAt)
                        .orderByAsc(Comment::getCreatedAt)
                        .orderByAsc(Comment::getId));

        List<Comment> comments = pageResult.getRecords();
        PageResult<CommentVO> result = new PageResult<>();
        result.setTotal(pageResult.getTotal());
        result.setPageNum(pageResult.getCurrent());
        result.setPageSize(pageResult.getSize());
        if (comments.isEmpty()) {
            result.setList(List.of());
            return result;
        }

        Map<Long, User> userMap = loadUsers(comments);
        result.setList(comments.stream()
                .map(item -> toVO(item, userMap))
                .toList());
        return result;
    }

    @Override
    public long count(int targetType, Long targetId) {
        return commentMapper.selectCount(new LambdaQueryWrapper<Comment>()
                .eq(Comment::getTargetType, targetType)
                .eq(Comment::getTargetId, targetId)
                .isNull(Comment::getDeletedAt));
    }

    /** 一次性加载评论人 + 被回复人，避免逐条查用户。 */
    private Map<Long, User> loadUsers(List<Comment> comments) {
        Set<Long> ids = new HashSet<>();
        for (Comment item : comments) {
            ids.add(item.getAccountId());
            if (item.getReplyAccountId() != null) {
                ids.add(item.getReplyAccountId());
            }
        }
        List<Long> idList = ids.stream().toList();
        if (idList.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectBatchIds(idList).stream()
                .collect(java.util.stream.Collectors.toMap(User::getId, u -> u, (a, b) -> a));
    }

    private CommentVO toVO(Comment item, Map<Long, User> userMap) {
        User user = userMap.get(item.getAccountId());
        User replyUser = item.getReplyAccountId() == null ? null : userMap.get(item.getReplyAccountId());
        return CommentVO.builder()
                .id(item.getId())
                .targetId(item.getTargetId())
                .userId(item.getAccountId())
                .parentId(item.getParentId())
                .rootId(item.getRootId())
                .replyAccountId(item.getReplyAccountId())
                .replyNickname(replyUser != null ? replyUser.getNickname() : null)
                .content(item.getContent())
                .nickname(user != null ? user.getNickname() : "匿名")
                .avatarPath(user != null ? user.getAvatarPath() : null)
                .ip(item.getIp())
                .locationName(item.getLocationName())
                .platform(item.getPlatform())
                .createdAt(item.getCreatedAt())
                .build();
    }
}
