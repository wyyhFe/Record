package com.record.common.exception;

public class CommentException extends BusinessException {

    public CommentException(String message) {
        super(ErrorCode.COMMENT_ERROR, message);
    }
}
