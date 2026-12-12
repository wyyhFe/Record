package com.record.modules.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.record.common.enums.CommonStatus;
import com.record.common.model.ApiResponse;
import com.record.common.model.PageResult;
import com.record.modules.auth.model.entity.Account;
import com.record.modules.auth.mapper.AccountMapper;
import com.record.modules.system.model.dto.UserMergeRequest;
import com.record.modules.system.model.vo.SystemUserVO;
import com.record.modules.system.service.AdminIdentityBindingService;
import com.record.modules.system.service.MenuService;
import com.record.modules.system.service.UserMergeService;
import com.record.modules.user.mapper.UserMapper;
import com.record.modules.user.model.entity.User;
import com.record.modules.auth.model.vo.IdentityVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 后台用户管理接口。
 */
@Tag(name = "后台用户管理")
@RestController
@RequestMapping("/system/user")
public class SystemUserController {

    private final UserMapper userMapper;
    private final AccountMapper accountMapper;
    private final MenuService menuService;
    private final AdminIdentityBindingService adminIdentityBindingService;
    private final UserMergeService userMergeService;

    public SystemUserController(UserMapper userMapper,
                                AccountMapper accountMapper,
                                MenuService menuService,
                                AdminIdentityBindingService adminIdentityBindingService,
                                UserMergeService userMergeService) {
        this.userMapper = userMapper;
        this.accountMapper = accountMapper;
        this.menuService = menuService;
        this.adminIdentityBindingService = adminIdentityBindingService;
        this.userMergeService = userMergeService;
    }

    @Operation(summary = "获取用户列表（分页，可按昵称/ID/状态筛选）")
    @GetMapping("/list")
    public ApiResponse<PageResult<SystemUserVO>> list(
            @RequestParam(defaultValue = "1") int currentPage,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) CommonStatus status,
            @RequestParam(defaultValue = "false") boolean includeMerged) {
        LambdaQueryWrapper<User> query = new LambdaQueryWrapper<User>()
                .orderByDesc(User::getCreatedAt);
        // 默认隐藏已合并账号（合并后"就是一个人"），审计场景显式开启
        if (!includeMerged) {
            query.isNull(User::getMergedIntoAccountId);
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            query.and(w -> {
                w.like(User::getNickname, kw);
                Long id = null;
                try {
                    id = Long.parseLong(kw);
                } catch (NumberFormatException ignored) {
                    // 非数字关键词只按昵称搜索
                }
                if (id != null) {
                    w.or().eq(User::getId, id);
                }
            });
        }
        if (status != null) {
            query.eq(User::getStatus, status);
        }
        Page<User> page = userMapper.selectPage(new Page<>(currentPage, pageSize), query);

        List<SystemUserVO> rows = page.getRecords().stream()
                .map(user -> SystemUserVO.builder()
                        .id(user.getId())
                        .nickname(user.getNickname())
                        .avatarPath(user.getAvatarPath())
                        .gender(user.getGender())
                        .birthday(user.getBirthday())
                        .signature(user.getSignature())
                        .status(user.getStatus())
                        .timezone(user.getTimezone())
                        .createdAt(user.getCreatedAt())
                        .mergedIntoAccountId(user.getMergedIntoAccountId())
                        .isAdmin(isAdminOf(user.getId()))
                        .build())
                .collect(Collectors.toList());

        PageResult<SystemUserVO> result = new PageResult<>();
        result.setList(rows);
        result.setTotal(page.getTotal());
        result.setPageNum(page.getCurrent());
        result.setPageSize(page.getSize());
        return ApiResponse.success(result);
    }

    private Boolean isAdminOf(Long accountId) {
        Account account = accountMapper.selectById(accountId);
        return account != null && Boolean.TRUE.equals(account.getIsAdmin());
    }

    @Operation(summary = "修改用户状态")
    @PutMapping("/{id}/status")
    public ApiResponse<Void> updateStatus(@PathVariable Long id, @RequestBody StatusUpdateRequest req) {
        User user = userMapper.selectById(id);
        if (user != null) {
            user.setStatus(req.status());
            userMapper.updateById(user);
        }
        return ApiResponse.success();
    }

    @Operation(summary = "设置/取消系统管理员（is_admin 提权）")
    @PutMapping("/{id}/admin")
    public ApiResponse<Void> setAdmin(@PathVariable Long id, @RequestBody AdminFlagRequest req) {
        Account account = accountMapper.selectById(id);
        if (account != null) {
            account.setIsAdmin(Boolean.TRUE.equals(req.admin()));
            accountMapper.updateById(account);
        }
        return ApiResponse.success();
    }

    // ==================== 第三方账号绑定管理 ====================

    @Operation(summary = "查看指定账号的第三方账号绑定列表")
    @GetMapping("/{accountId}/identities")
    public ApiResponse<List<IdentityVO>> listIdentities(@PathVariable Long accountId) {
        return ApiResponse.success(adminIdentityBindingService.listByAccountId(accountId));
    }

    @Operation(summary = "后台强制解绑指定第三方账号（不做'至少保留一个'校验）")
    @DeleteMapping("/{accountId}/identities/{bindingId}")
    public ApiResponse<Void> forceUnbind(@PathVariable Long accountId, @PathVariable Long bindingId) {
        adminIdentityBindingService.forceUnbind(accountId, bindingId);
        return ApiResponse.success();
    }

    // ==================== 用户合并 ====================

    @Operation(summary = "合并两个用户：把 source 的全部业务数据迁移到 target，并禁用 source")
    @PostMapping("/merge")
    public ApiResponse<Void> merge(@Valid @RequestBody UserMergeRequest request) {
        userMergeService.merge(request.getSourceUserId(), request.getTargetUserId());
        return ApiResponse.success();
    }

    /** 状态更新请求体。 */
    record StatusUpdateRequest(CommonStatus status) {}

    /** is_admin 设置请求体。 */
    record AdminFlagRequest(Boolean admin) {}
}
