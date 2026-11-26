"""雪花 ID 生成器 —— 对齐 Java MyBatis-Plus ASSIGN_ID，用于应用侧生成 BIGINT 主键。

biz_ai_call_log / biz_ai_bill_analysis_record 等表的主键无 AUTO_INCREMENT，
由应用生成雪花 ID（Java 侧 MyBatis-Plus 自动填充）；Python agent 写这两张表时
需自行生成同量级 BIGINT 主键。
"""

from __future__ import annotations

import threading
import time

# Twitter/MyBatis-Plus 常用纪元，保证生成值 ~19 位且在 BIGINT 范围内
_EPOCH = 1288834974657

_WORKER_ID = 1  # 单实例 agent，固定即可

_lock = threading.Lock()
_last_ts = 0
_seq = 0


def next_id() -> int:
    """生成一个全局唯一的雪花 ID（BIGINT）。线程安全。"""
    global _last_ts, _seq
    with _lock:
        ts = int(time.time() * 1000)
        if ts == _last_ts:
            _seq = (_seq + 1) & 0xFFF  # 12 位序列号
            if _seq == 0:  # 当前毫秒序列耗尽，自旋到下一毫秒
                while ts <= _last_ts:
                    ts = int(time.time() * 1000)
        else:
            _seq = 0
        _last_ts = ts
        return ((ts - _EPOCH) << 22) | (_WORKER_ID << 12) | _seq
