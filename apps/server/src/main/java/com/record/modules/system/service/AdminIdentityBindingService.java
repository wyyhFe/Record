package com.record.modules.system.service;

import com.record.modules.auth.model.vo.IdentityVO;

import java.util.List;

/**
 * 后台第三方账号绑定管理（sys_identity_binding）。
 * 区别于用户端：
 * <ul>
 *     <li>不做"至少保留一个"校验，允许强制解绑</li>
 *     <li>按绑定主键 ID 操作，避免误删错平台</li>
 * </ul>
 */
public interface AdminIdentityBindingService {

    List<IdentityVO> listByAccountId(Long accountId);

    /** 强制解绑：按主键删除。 */
    void forceUnbind(Long accountId, Long bindingId);
}
