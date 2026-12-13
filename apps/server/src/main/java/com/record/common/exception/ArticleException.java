package com.record.common.exception;

public class ArticleException extends BusinessException {

    public ArticleException(String message) {
        super(ErrorCode.ARTICLE_ERROR, message);
    }
}
