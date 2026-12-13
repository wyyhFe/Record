package com.record.modules.comment.service.impl;

import com.record.common.exception.CommentException;
import com.record.common.util.ClientInfo;
import com.record.modules.comment.mapper.CommentMapper;
import com.record.modules.comment.model.dto.CommentCreateRequest;
import com.record.modules.comment.model.entity.Comment;
import com.record.modules.comment.model.TargetType;
import com.record.modules.user.mapper.UserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CommentServiceImpl 单元测试")
class CommentServiceImplTest {

    @Mock
    private CommentMapper commentMapper;
    @Mock
    private UserMapper userMapper;

    private CommentServiceImpl commentService;

    @BeforeEach
    void setUp() {
        commentService = new CommentServiceImpl(commentMapper, userMapper);
    }

    @Test
    @DisplayName("顶级评论：parentId/rootId/replyAccountId 均为空")
    void add_topLevel() {
        CommentCreateRequest req = new CommentCreateRequest();
        req.setContent("第一条评论");
        req.setParentId(null);

        commentService.add(TargetType.ARTICLE, 10L, 100L, req, new ClientInfo("1.2.3.4", "ua", 1));

        ArgumentCaptor<Comment> captor = ArgumentCaptor.forClass(Comment.class);
        verify(commentMapper).insert(captor.capture());
        Comment saved = captor.getValue();
        assertEquals(TargetType.ARTICLE, saved.getTargetType());
        assertEquals(10L, saved.getTargetId());
        assertEquals(100L, saved.getAccountId());
        assertNull(saved.getParentId());
        assertNull(saved.getRootId());
        assertNull(saved.getReplyAccountId());
        assertEquals("1.2.3.4", saved.getIp());
        assertEquals(1, saved.getPlatform());
    }

    @Test
    @DisplayName("回复顶级评论：rootId=父评论 id，replyAccountId=父评论人")
    void add_replyToTop() {
        Comment parent = new Comment();
        parent.setId(500L);
        parent.setTargetType(TargetType.ARTICLE);
        parent.setTargetId(10L);
        parent.setAccountId(200L);
        parent.setRootId(null);
        when(commentMapper.selectById(500L)).thenReturn(parent);

        CommentCreateRequest req = new CommentCreateRequest();
        req.setContent("回复楼主");
        req.setParentId(500L);

        commentService.add(TargetType.ARTICLE, 10L, 100L, req, null);

        ArgumentCaptor<Comment> captor = ArgumentCaptor.forClass(Comment.class);
        verify(commentMapper).insert(captor.capture());
        Comment saved = captor.getValue();
        assertEquals(500L, saved.getParentId());
        assertEquals(500L, saved.getRootId());
        assertEquals(200L, saved.getReplyAccountId());
    }

    @Test
    @DisplayName("回复楼中楼评论：rootId 沿用父评论的 rootId")
    void add_replyToFloor() {
        Comment parent = new Comment();
        parent.setId(600L);
        parent.setTargetType(TargetType.ARTICLE);
        parent.setTargetId(10L);
        parent.setAccountId(200L);
        parent.setRootId(500L);
        when(commentMapper.selectById(600L)).thenReturn(parent);

        CommentCreateRequest req = new CommentCreateRequest();
        req.setContent("回复楼上");
        req.setParentId(600L);

        commentService.add(TargetType.ARTICLE, 10L, 100L, req, null);

        ArgumentCaptor<Comment> captor = ArgumentCaptor.forClass(Comment.class);
        verify(commentMapper).insert(captor.capture());
        assertEquals(500L, captor.getValue().getRootId());
    }

    @Test
    @DisplayName("父评论不属于当前目标时抛错")
    void add_parentNotInTargetThrows() {
        Comment parent = new Comment();
        parent.setId(500L);
        parent.setTargetType(TargetType.ARTICLE);
        parent.setTargetId(99L);
        when(commentMapper.selectById(500L)).thenReturn(parent);

        CommentCreateRequest req = new CommentCreateRequest();
        req.setContent("非法回复");
        req.setParentId(500L);

        assertThrows(CommentException.class,
                () -> commentService.add(TargetType.ARTICLE, 10L, 100L, req, null));
    }
}
