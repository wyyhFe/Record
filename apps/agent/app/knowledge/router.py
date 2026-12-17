"""知识库域路由 —— 对齐 Java KnowledgeController（/knowledge/*）。"""

from __future__ import annotations

from typing import Annotated, Any

from fastapi import APIRouter, Depends, Form, Query, UploadFile
from sqlalchemy.orm import Session

from app.core.common.response import ApiResponse
from app.core.db import get_db
from app.core.deps import AccountId
from app.knowledge import schemas
from app.knowledge.service import get_knowledge_service

router = APIRouter(prefix="/knowledge", tags=["knowledge"])
_Db = Annotated[Session, Depends(get_db)]


@router.post("/bases/create")
def create_base(req: schemas.CreateKnowledgeBaseRequest, account_id: AccountId, db: _Db) -> dict[str, Any]:
    svc = get_knowledge_service()
    row = svc.create_base(db, account_id, req.name, req.code, req.description, req.visibility)
    return ApiResponse.success(schemas.knowledge_base_vo(row))


@router.get("/bases/list")
def list_bases(account_id: AccountId, db: _Db) -> dict[str, Any]:
    svc = get_knowledge_service()
    rows = svc.list_bases(db, account_id)
    return ApiResponse.success([schemas.knowledge_base_vo(r) for r in rows])


@router.post("/documents/create")
def create_document(req: schemas.CreateDocumentRequest, account_id: AccountId, db: _Db) -> dict[str, Any]:
    svc = get_knowledge_service()
    row = svc.create_document(
        db,
        account_id,
        req.knowledge_base_id,
        req.title,
        req.source_type,
        req.file_path,
        req.mime_type,
    )
    return ApiResponse.success(schemas.knowledge_document_vo(row))


@router.post("/documents/upload")
def upload_document(
    account_id: AccountId,
    db: _Db,
    knowledge_base_id: int = Form(...),
    file: UploadFile = Form(...),
    title: str | None = Form(None),
) -> dict[str, Any]:
    svc = get_knowledge_service()
    filename = file.filename or "upload.txt"
    content = file.file.read()
    result = svc.upload_document(db, account_id, knowledge_base_id, title, filename, content)
    return ApiResponse.success(result)


@router.get("/documents/list")
def list_documents(
    account_id: AccountId,
    db: _Db,
    knowledge_base_id: int = Query(..., alias="knowledgeBaseId"),
) -> dict[str, Any]:
    svc = get_knowledge_service()
    rows = svc.list_documents(db, account_id, knowledge_base_id)
    return ApiResponse.success([schemas.knowledge_document_vo(r) for r in rows])


@router.get("/tasks/list")
def list_tasks(
    account_id: AccountId,
    db: _Db,
    knowledge_base_id: int = Query(..., alias="knowledgeBaseId"),
    document_id: int | None = Query(None, alias="documentId"),
) -> dict[str, Any]:
    svc = get_knowledge_service()
    rows = svc.list_tasks(db, account_id, knowledge_base_id, document_id)
    return ApiResponse.success([schemas.chunk_task_vo(r) for r in rows])


@router.get("/search")
def search(
    account_id: AccountId,
    db: _Db,
    knowledge_base_id: int = Query(..., alias="knowledgeBaseId"),
    query: str = Query(...),
    top_k: int = Query(5, alias="topK"),
) -> dict[str, Any]:
    svc = get_knowledge_service()
    result = svc.search_chunks(db, account_id, knowledge_base_id, query, top_k)
    return ApiResponse.success(result)


@router.post("/rag/ask")
def rag_ask(req: schemas.RagAskRequest, account_id: AccountId, db: _Db) -> dict[str, Any]:
    svc = get_knowledge_service()
    result = svc.ask_rag(db, account_id, req.knowledge_base_id, req.question, req.top_k)
    return ApiResponse.success(result)