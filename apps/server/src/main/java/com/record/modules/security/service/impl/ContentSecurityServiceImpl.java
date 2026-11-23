package com.record.modules.security.service.impl;

import com.record.modules.security.model.ContentCheckResult;
import com.record.modules.security.service.ContentSecurityService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 内容安全一期实现（D11）。
 *
 * <p>小程序 msg_sec_check 通道随微信集成整体下线；一期先全放行，
 * 公开可见内容（PUBLIC 日记/评论）由管理后台人工巡查兜底。
 * TODO(二期)：接入自建敏感词服务或阿里云内容安全（接口签名保持不变，直接换实现类）。</p>
 */
@Service
public class ContentSecurityServiceImpl implements ContentSecurityService {

    private static final Logger log = LoggerFactory.getLogger(ContentSecurityServiceImpl.class);

    @Override
    public ContentCheckResult checkText(String content, int scene) {
        log.debug("content security pass-through (Noop): text.length={}, scene={}",
                content == null ? 0 : content.length(), scene);
        return ContentCheckResult.safe();
    }

    @Override
    public ContentCheckResult checkImage(String mediaUrl) {
        log.debug("content security pass-through (Noop): mediaUrl={}", mediaUrl);
        return ContentCheckResult.safe();
    }
}
