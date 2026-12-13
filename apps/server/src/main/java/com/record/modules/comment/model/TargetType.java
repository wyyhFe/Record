package com.record.modules.comment.model;

/**
 * 通用目标类型（biz_comment / biz_like / biz_tag_rel 的 target_type）。
 */
public final class TargetType {

    /** 日记。 */
    public static final int DIARY = 1;

    /** 文章。 */
    public static final int ARTICLE = 2;

    private TargetType() {
    }
}
