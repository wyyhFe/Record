"""知识库域枚举 —— 与已部署 MySQL TINYINT 列一一对应（D17 标准）。

Java 侧用 @EnumValue 把这些 int code 存进 TINYINT 列（KnowledgeDocStatus 等），
Python 侧沿用同一份 code，保证与既有数据字节兼容。API JSON 输出沿用 code（int）。
"""

from __future__ import annotations

from enum import IntEnum


class KnowledgeVisibility(IntEnum):
    PRIVATE = 1
    PUBLIC = 2


class KnowledgeDocStatus(IntEnum):
    PENDING = 1
    PARSING = 2
    VECTORIZED = 3
    FAILED = 4


class KnowledgeSourceType(IntEnum):
    UPLOAD = 1
    URL = 2
    MANUAL = 3


class KnowledgeChunkStatus(IntEnum):
    PENDING = 1
    VECTORIZED = 2
    FAILED = 3


class ChunkTaskType(IntEnum):
    PARSE = 1
    EMBED = 2
    REINDEX = 3
    DELETE_VECTOR = 4


class ChunkTaskStatus(IntEnum):
    PENDING = 1
    RUNNING = 2
    SUCCESS = 3
    FAILED = 4