package com.record.modules.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.common.enums.CommonStatus;
import com.record.common.enums.CredentialType;
import com.record.common.exception.BusinessException;
import com.record.common.exception.ErrorCode;
import com.record.modules.auth.mapper.AccountCredentialMapper;
import com.record.modules.auth.model.entity.AccountCredential;
import com.record.modules.diary.service.DiaryService;
import com.record.modules.user.mapper.UserMapper;
import com.record.modules.user.model.dto.UserProfileUpdateRequest;
import com.record.modules.user.model.entity.User;
import com.record.modules.user.model.vo.PublicUserVO;
import com.record.modules.user.model.vo.UserProfileVO;
import com.record.modules.user.service.UserService;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 账号资料服务实现（账号模型 v2）。
 * 手机号等登录凭证已迁移到 sys_credential，本服务只读写 sys_account 档案字段。
 */
@Service
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;
    private final AccountCredentialMapper accountCredentialMapper;
    private final DiaryService diaryService;

    public UserServiceImpl(UserMapper userMapper,
                           AccountCredentialMapper accountCredentialMapper,
                           @Lazy DiaryService diaryService) {
        this.userMapper = userMapper;
        this.accountCredentialMapper = accountCredentialMapper;
        this.diaryService = diaryService;
    }

    @Override
    public UserProfileVO getCurrentProfile(Long userId) {
        return toVO(requireAccount(userId));
    }

    @Override
    @Transactional
    public UserProfileVO updateProfile(Long userId, UserProfileUpdateRequest request) {
        User user = requireAccount(userId);
        user.setNickname(request.getNickname());
        user.setAvatarPath(request.getAvatarPath());
        user.setGender(request.getGender());
        user.setBirthday(request.getBirthday());
        user.setSignature(request.getSignature());
        userMapper.updateById(user);
        return toVO(userMapper.selectById(userId));
    }

    @Override
    public PublicUserVO getPublicProfile(Long userId) {
        User user = requireAccount(userId);
        if (user.getStatus() != CommonStatus.ENABLED) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return PublicUserVO.builder()
                .id(user.getId())
                .nickname(user.getNickname())
                .avatarPath(user.getAvatarPath())
                .signature(user.getSignature())
                .createdAt(user.getCreatedAt())
                .publicDiaryCount(diaryService.countPublicByUser(userId))
                .build();
    }

    private User requireAccount(Long accountId) {
        User user = userMapper.selectById(accountId);
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        return user;
    }

    /** 手机号凭证脱敏展示（无凭证返回 null）。 */
    private String maskedPhone(Long accountId) {
        AccountCredential credential = accountCredentialMapper.selectOne(new LambdaQueryWrapper<AccountCredential>()
                .eq(AccountCredential::getAccountId, accountId)
                .eq(AccountCredential::getCredentialType, CredentialType.PHONE)
                .last("LIMIT 1"));
        if (credential == null) {
            return null;
        }
        String phone = credential.getIdentifier();
        return phone.length() == 11 ? phone.substring(0, 3) + "****" + phone.substring(7) : phone;
    }

    private UserProfileVO toVO(User user) {
        return UserProfileVO.builder()
                .id(user.getId())
                .phone(maskedPhone(user.getId()))
                .nickname(user.getNickname())
                .avatarPath(user.getAvatarPath())
                .gender(user.getGender())
                .birthday(user.getBirthday())
                .signature(user.getSignature())
                .diaryCount(diaryService.countByUser(user.getId()))
                .createdAt(user.getCreatedAt())
                .build();
    }
}
