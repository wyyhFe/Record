package com.record.modules.user.service;

import com.record.modules.user.model.dto.UserProfileUpdateRequest;
import com.record.modules.user.model.vo.PublicUserVO;
import com.record.modules.user.model.vo.UserProfileVO;

public interface UserService {

    UserProfileVO getCurrentProfile(Long userId);

    UserProfileVO updateProfile(Long userId, UserProfileUpdateRequest request);

    /**
     * 获取指定账号的公开资料（供他人主页展示，不含敏感信息）。
     */
    PublicUserVO getPublicProfile(Long userId);
}
