package com.record.modules.billmail.service;

import com.record.common.model.PageResult;
import com.record.common.util.PageQuery;
import com.record.modules.billmail.model.dto.BillMailConfigRequest;
import com.record.modules.billmail.model.dto.BillMailImportRequest;
import com.record.modules.billmail.model.vo.BillMailConfigVO;
import com.record.modules.billmail.model.vo.BillMailImportResultVO;
import com.record.modules.billmail.model.vo.BillMailRecordVO;

/**
 * 账单邮箱服务：邮箱配置、导入记录、填码导入、手动检查。
 */
public interface BillMailService {

    /** 查询当前用户的邮箱监听配置；未配置返回 null。 */
    BillMailConfigVO getConfig(Long userId);

    /** 保存（upsert）邮箱监听配置；保存前会做一次 IMAP 连通性校验。 */
    BillMailConfigVO saveConfig(Long userId, BillMailConfigRequest request);

    /** 分页查询导入记录；status 为空查全部。 */
    PageResult<BillMailRecordVO> listRecords(Long userId, String status, PageQuery pageQuery);

    /** 填解压码：解 zip → 解析 xlsx → 导入账本（自动建同名标签）。 */
    BillMailImportResultVO importRecord(Long userId, Long recordId, BillMailImportRequest request);

    /** 忽略一封待导入邮件。 */
    void dismissRecord(Long userId, Long recordId);

    /** 手动触发一次邮箱轮询，返回新增记录数。 */
    int checkNow(Long userId);
}
