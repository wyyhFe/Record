package com.record.modules.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.record.common.exception.BusinessException;
import com.record.common.exception.ErrorCode;
import com.record.modules.auth.mapper.IdentityBindingMapper;
import com.record.modules.auth.model.entity.IdentityBinding;
import com.record.modules.auth.model.vo.IdentityVO;
import com.record.modules.system.service.AdminIdentityBindingService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 后台第三方账号绑定管理实现（sys_identity_binding，账号模型 v2）。
 */
@Service
public class AdminIdentityBindingServiceImpl implements AdminIdentityBindingService {

    private final IdentityBindingMapper identityBindingMapper;

    public AdminIdentityBindingServiceImpl(IdentityBindingMapper identityBindingMapper) {
        this.identityBindingMapper = identityBindingMapper;
    }

    @Override
    public List<IdentityVO> listByAccountId(Long accountId) {
        List<IdentityBinding> bindings = identityBindingMapper.selectList(new LambdaQueryWrapper<IdentityBinding>()
                .eq(IdentityBinding::getAccountId, accountId)
                .orderByAsc(IdentityBinding::getBoundAt));
        return bindings.stream().map(this::toVO).toList();
    }

    @Override
    @Transactional
    public void forceUnbind(Long accountId, Long bindingId) {
        IdentityBinding binding = identityBindingMapper.selectById(bindingId);
        if (binding == null || !binding.getAccountId().equals(accountId)) {
            throw new BusinessException(ErrorCode.USER_ERROR, "绑定记录不存在或与账号不匹配");
        }
        identityBindingMapper.deleteById(bindingId);
    }

    private IdentityVO toVO(IdentityBinding binding) {
        return IdentityVO.builder()
                .id(binding.getId())
                .provider(binding.getProvider())
                .providerUserId(mask(binding.getProviderUserId()))
                .nickname(binding.getNickname())
                .avatarUrl(binding.getAvatarUrl())
                .boundAt(binding.getBoundAt())
                .build();
    }

    private String mask(String providerUserId) {
        if (providerUserId == null || providerUserId.length() <= 6) {
            return providerUserId;
        }
        return providerUserId.substring(0, 2) + "****" + providerUserId.substring(providerUserId.length() - 4);
    }
}
