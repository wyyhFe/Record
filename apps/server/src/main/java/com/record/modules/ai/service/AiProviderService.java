package com.record.modules.ai.service;

import com.record.modules.ai.model.dto.AiProviderSaveRequest;
import com.record.modules.ai.model.dto.AiProviderTestRequest;
import com.record.modules.ai.model.vo.AiProviderTestVO;
import com.record.modules.ai.model.vo.AiProviderVO;

import java.util.List;

/**
 * 模型供应商绑定管理：用户级 CRUD + 连通性测试。
 * 系统级 biz_ai_provider 本期只做数据层支持，不暴露管理接口。
 */
public interface AiProviderService {

    /** 用户自己的绑定 + 系统级共享绑定。 */
    List<AiProviderVO> list(Long userId);

    /** 新建/编辑用户级绑定；编辑时 apiKey 留空表示沿用旧 Key。返回保存后的视图。 */
    AiProviderVO save(Long userId, AiProviderSaveRequest request);

    /** 删除用户级绑定；若删除的是默认绑定，自动提升剩余第一条为默认。 */
    void delete(Long userId, Long id);

    /** 设为默认绑定（同用户唯一）。 */
    void setDefault(Long userId, Long id);

    /** 连通性测试：providerId 走已保存配置，否则按草稿参数直连。 */
    AiProviderTestVO test(Long userId, AiProviderTestRequest request);
}
