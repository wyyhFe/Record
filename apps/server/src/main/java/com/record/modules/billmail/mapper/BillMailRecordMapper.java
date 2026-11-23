package com.record.modules.billmail.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.record.modules.billmail.model.entity.BillMailRecord;
import org.apache.ibatis.annotations.Mapper;

/** 账单邮件导入记录 Mapper。 */
@Mapper
public interface BillMailRecordMapper extends BaseMapper<BillMailRecord> {
}
