package com.record.modules.article.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.record.common.cache.DictionaryCacheService;
import com.record.common.context.AccountContext;
import com.record.common.exception.ArticleException;
import com.record.common.model.PageResult;
import com.record.common.util.AuthUtil;
import com.record.common.util.ClientInfo;
import com.record.modules.article.mapper.ArticleCategoryMapper;
import com.record.modules.article.mapper.ArticleMapper;
import com.record.modules.article.model.dto.ArticleUpsertRequest;
import com.record.modules.article.model.entity.Article;
import com.record.modules.article.model.entity.ArticleCategory;
import com.record.modules.article.model.vo.ArticleVO;
import com.record.modules.article.service.ArticleService;
import com.record.modules.article.util.MarkdownTextUtil;
import com.record.modules.comment.model.TargetType;
import com.record.modules.comment.model.dto.CommentCreateRequest;
import com.record.modules.comment.model.entity.Comment;
import com.record.modules.comment.model.vo.CommentVO;
import com.record.modules.comment.service.CommentService;
import com.record.modules.comment.service.LikeService;
import com.record.modules.comment.service.TagRelService;
import com.record.modules.user.model.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 文章服务实现。
 * 作者 = 后台发布账号；管理端写（create/update/delete）要求本人或管理员，
 * C 端只读（publicList/publicDetail）只回已发布（发布即公开）的文章。
 */
@Service
public class ArticleServiceImpl implements ArticleService {

    private final ArticleMapper articleMapper;
    private final ArticleCategoryMapper categoryMapper;
    private final CommentService commentService;
    private final LikeService likeService;
    private final TagRelService tagRelService;
    private final DictionaryCacheService dictionaryCache;

    public ArticleServiceImpl(ArticleMapper articleMapper,
                              ArticleCategoryMapper categoryMapper,
                              CommentService commentService,
                              LikeService likeService,
                              TagRelService tagRelService,
                              DictionaryCacheService dictionaryCache) {
        this.articleMapper = articleMapper;
        this.categoryMapper = categoryMapper;
        this.commentService = commentService;
        this.likeService = likeService;
        this.tagRelService = tagRelService;
        this.dictionaryCache = dictionaryCache;
    }

    @Override
    @Transactional
    public ArticleVO create(ArticleUpsertRequest request) {
        Long authorId = currentAccountId();
        Article article = new Article();
        applyRequest(article, authorId, request, true);
        articleMapper.insert(article);
        tagRelService.replace(TargetType.ARTICLE, article.getId(), authorId, request.getTagIds());
        return buildVO(article, true, authorId);
    }

    @Override
    @Transactional
    public ArticleVO update(Long articleId, ArticleUpsertRequest request) {
        Article article = requireOwnedOrAdmin(articleId);
        Long operatorId = currentAccountId();
        applyRequest(article, article.getAccountId(), request, false);
        articleMapper.updateById(article);
        tagRelService.replace(TargetType.ARTICLE, articleId, article.getAccountId(), request.getTagIds());
        return buildVO(article, true, operatorId);
    }

    @Override
    public ArticleVO detail(Long articleId) {
        Article article = requireOwnedOrAdmin(articleId);
        return buildVO(article, true, currentAccountId());
    }

    @Override
    @Transactional
    public ArticleVO publicDetail(Long articleId) {
        Article article = requireAccessible(articleId);
        int views = article.getViewCount() == null ? 0 : article.getViewCount();
        article.setViewCount(views + 1);
        articleMapper.updateById(article);
        return buildVO(article, true, AccountContext.getAccountId());
    }

    @Override
    @Transactional
    public void delete(Long articleId) {
        Article article = requireOwnedOrAdmin(articleId);
        Article update = new Article();
        update.setId(articleId);
        update.setDeletedAt(LocalDateTime.now());
        articleMapper.updateById(update);
        tagRelService.deleteByTarget(TargetType.ARTICLE, articleId);
    }

    @Override
    public PageResult<ArticleVO> adminList(Long categoryId, Integer published, Integer pinned,
                                           String keyword, long current, long size) {
        LambdaQueryWrapper<Article> wrapper = new LambdaQueryWrapper<Article>()
                .isNull(Article::getDeletedAt)
                .eq(categoryId != null, Article::getCategoryId, categoryId)
                .eq(published != null, Article::getPublished, published)
                .eq(pinned != null, Article::getPinned, pinned)
                .and(keyword != null && !keyword.isBlank(),
                        w -> w.like(Article::getTitle, keyword)
                                .or().like(Article::getSummary, keyword)
                                .or().like(Article::getContent, keyword))
                .orderByDesc(Article::getPinned)
                .orderByDesc(Article::getPublishedAt)
                .orderByDesc(Article::getId);
        Page<Article> page = articleMapper.selectPage(new Page<>(current, size), wrapper);
        return toPageResult(page, false);
    }

    @Override
    public PageResult<ArticleVO> publicList(Long categoryId, String keyword, long current, long size) {
        LambdaQueryWrapper<Article> wrapper = new LambdaQueryWrapper<Article>()
                .isNull(Article::getDeletedAt)
                .eq(Article::getPublished, 1)
                .eq(categoryId != null, Article::getCategoryId, categoryId)
                .and(keyword != null && !keyword.isBlank(),
                        w -> w.like(Article::getTitle, keyword)
                                .or().like(Article::getSummary, keyword)
                                .or().like(Article::getContent, keyword))
                .orderByDesc(Article::getPinned)
                .orderByDesc(Article::getPublishedAt)
                .orderByDesc(Article::getId);
        Page<Article> page = articleMapper.selectPage(new Page<>(current, size), wrapper);
        return toPageResult(page, false);
    }

    @Override
    @Transactional
    public void toggleLike(Long articleId) {
        Long viewerId = requireLogin();
        Article article = requireAccessible(articleId);
        int likes = article.getLikeCount() == null ? 0 : article.getLikeCount();
        boolean liked = likeService.toggle(TargetType.ARTICLE, articleId, viewerId, ClientInfo.fromRequest());
        article.setLikeCount(liked ? likes + 1 : Math.max(likes - 1, 0));
        articleMapper.updateById(article);
    }

    @Override
    @Transactional
    public void addComment(Long articleId, CommentCreateRequest request) {
        Long accountId = requireLogin();
        Article article = requireAccessible(articleId);
        commentService.add(TargetType.ARTICLE, articleId, accountId, request, ClientInfo.fromRequest());
        int count = article.getCommentCount() == null ? 0 : article.getCommentCount();
        article.setCommentCount(count + 1);
        articleMapper.updateById(article);
    }

    @Override
    @Transactional
    public void deleteComment(Long commentId) {
        Comment comment = commentService.findById(commentId);
        if (!comment.getTargetType().equals(TargetType.ARTICLE)) {
            throw new ArticleException("评论不存在");
        }
        Long viewerId = requireLogin();
        Article article = articleMapper.selectById(comment.getTargetId());
        if (article == null || article.getDeletedAt() != null) {
            throw new ArticleException("文章不存在");
        }
        boolean isCommentAuthor = comment.getAccountId().equals(viewerId);
        boolean isArticleOwner = article.getAccountId().equals(viewerId);
        if (!isCommentAuthor && !isArticleOwner && !AuthUtil.isAdmin()) {
            throw new ArticleException("没有权限删除该评论");
        }
        commentService.delete(commentId);
        int count = article.getCommentCount() == null ? 0 : article.getCommentCount();
        article.setCommentCount(Math.max(count - 1, 0));
        articleMapper.updateById(article);
    }

    @Override
    public PageResult<CommentVO> comments(Long articleId, int page, int size) {
        requireAccessible(articleId);
        return commentService.list(TargetType.ARTICLE, articleId, page, size);
    }

    @Override
    public long countPublishedByCategory(Long categoryId) {
        if (categoryId == null) {
            return 0;
        }
        return articleMapper.selectCount(new LambdaQueryWrapper<Article>()
                .eq(Article::getCategoryId, categoryId)
                .eq(Article::getPublished, 1)
                .isNull(Article::getDeletedAt));
    }

    // ==================== 内部：装配 VO ====================

    private PageResult<ArticleVO> toPageResult(Page<Article> page, boolean withContent) {
        PageResult<ArticleVO> result = new PageResult<>();
        result.setTotal(page.getTotal());
        result.setPageNum(page.getCurrent());
        result.setPageSize(page.getSize());
        if (page.getRecords().isEmpty()) {
            result.setList(List.of());
            return result;
        }
        Map<Long, ArticleCategory> categoryMap = loadCategories(page.getRecords());
        Long viewerId = AccountContext.getAccountId();
        result.setList(page.getRecords().stream()
                .map(item -> buildVO(item, categoryMap.get(item.getCategoryId()), withContent, viewerId))
                .toList());
        return result;
    }

    private ArticleVO buildVO(Article article, boolean withContent, Long viewerId) {
        ArticleCategory category = article.getCategoryId() == null ? null : categoryMapper.selectById(article.getCategoryId());
        return buildVO(article, category, withContent, viewerId);
    }

    private ArticleVO buildVO(Article article, ArticleCategory category, boolean withContent, Long viewerId) {
        User author = dictionaryCache.getUserById(article.getAccountId());
        List<Long> tagIds = tagRelService.listTagIds(TargetType.ARTICLE, article.getId());
        return ArticleVO.builder()
                .id(article.getId())
                .authorId(article.getAccountId())
                .authorNickname(author != null ? author.getNickname() : null)
                .authorAvatar(author != null ? author.getAvatarPath() : null)
                .categoryId(article.getCategoryId())
                .categoryName(category != null ? category.getName() : null)
                .title(article.getTitle())
                .summary(article.getSummary())
                .content(withContent ? article.getContent() : null)
                .coverPath(article.getCoverPath())
                .published(article.getPublished())
                .publishedAt(article.getPublishedAt())
                .pinned(article.getPinned())
                .viewCount(article.getViewCount())
                .likeCount(article.getLikeCount())
                .liked(likeService.isLiked(TargetType.ARTICLE, article.getId(), viewerId))
                .commentCount(article.getCommentCount())
                .tagIds(tagIds)
                .createdAt(article.getCreatedAt())
                .build();
    }

    private Map<Long, ArticleCategory> loadCategories(List<Article> articles) {
        List<Long> ids = articles.stream()
                .map(Article::getCategoryId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            // 用可变空 Map：调用方会以 null（categoryId 为空的文章）查此 Map，
            // Map.of() 是不可变实现，get(null) 会抛 NPE。
            return Collections.emptyMap();
        }
        return categoryMapper.selectBatchIds(ids).stream()
                .collect(java.util.stream.Collectors.toMap(ArticleCategory::getId, c -> c, (a, b) -> a));
    }

    // ==================== 内部：请求应用与校验 ====================

    private void applyRequest(Article article, Long authorId, ArticleUpsertRequest request, boolean creating) {
        if (creating) {
            article.setAccountId(authorId);
            article.setLikeCount(0);
            article.setCommentCount(0);
            article.setViewCount(0);
        }
        article.setTitle(request.getTitle().trim());
        article.setCategoryId(request.getCategoryId());
        article.setCoverPath(request.getCoverPath());

        String content = request.getContent();
        article.setContent(content);
        String plainText = MarkdownTextUtil.toPlainText(content);
        article.setSummary(resolveSummary(request.getSummary(), plainText));

        boolean publish = Boolean.TRUE.equals(request.getPublished());
        if (publish && !isPublished(article)) {
            article.setPublished(1);
            article.setPublishedAt(LocalDateTime.now());
        } else if (!publish) {
            article.setPublished(0);
        }
        if (Boolean.TRUE.equals(request.getPinned()) && !Integer.valueOf(1).equals(article.getPinned())) {
            article.setPinned(1);
        } else if (!Boolean.TRUE.equals(request.getPinned())) {
            article.setPinned(0);
        }
    }

    private String resolveSummary(String summary, String plainText) {
        if (summary != null && !summary.isBlank()) {
            return summary.trim();
        }
        return MarkdownTextUtil.summaryOf(plainText, 160);
    }

    private static boolean isPublished(Article article) {
        return Integer.valueOf(1).equals(article.getPublished());
    }

    private Article requireOwnedOrAdmin(Long articleId) {
        Article article = articleMapper.selectById(articleId);
        if (article == null || article.getDeletedAt() != null) {
            throw new ArticleException("文章不存在");
        }
        Long viewerId = currentAccountId();
        if (AuthUtil.isAdmin() || viewerId.equals(article.getAccountId())) {
            return article;
        }
        throw new ArticleException("文章不存在或无权限访问");
    }

    /** 可读性校验：管理员/作者本人/已发布，否则拒绝。 */
    private Article requireAccessible(Long articleId) {
        Article article = articleMapper.selectById(articleId);
        if (article == null || article.getDeletedAt() != null) {
            throw new ArticleException("文章不存在");
        }
        if (AuthUtil.isAdmin()) {
            return article;
        }
        Long viewerId = AccountContext.getAccountId();
        if (viewerId != null && viewerId.equals(article.getAccountId())) {
            return article;
        }
        if (!isPublished(article)) {
            throw new ArticleException("文章不存在或无权限访问");
        }
        return article;
    }

    private Long requireLogin() {
        Long accountId = AccountContext.getAccountId();
        if (accountId == null) {
            throw new ArticleException("请先登录");
        }
        return accountId;
    }

    private static Long currentAccountId() {
        Long accountId = AccountContext.getAccountId();
        if (accountId == null) {
            throw new ArticleException("请先登录");
        }
        return accountId;
    }
}
