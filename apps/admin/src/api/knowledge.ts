import { http } from "@/utils/http";

// ==================== 知识库管理 ====================

export type KnowledgeBaseVO = {
  id: number;
  name: string;
  code: string;
  description: string;
  /** 1=启用 0=停用 */
  status: number;
  /** 1=私有 2=公开 */
  visibility: number;
  createdAt: string;
};

export type KnowledgeDocumentVO = {
  id: number;
  knowledgeBaseId: number;
  title: string;
  /** 1=上传 2=URL 3=手工录入 */
  sourceType: number;
  fileName: string;
  /** 1=待处理 2=解析中 3=已向量化 4=失败 */
  status: number;
  chunkCount: number;
  lastError: string;
  createdAt: string;
  updatedAt?: string;
};

export type KnowledgeChunkTaskVO = {
  id: number;
  knowledgeBaseId: number;
  documentId: number;
  /** 1=解析 2=向量化 3=重建 4=删向量 */
  taskType: number;
  /** 1=待处理 2=运行中 3=成功 4=失败 */
  status: number;
  retryCount: number;
  lastError: string;
  startedAt: string;
  finishedAt: string;
};

/** 知识库归属 AI 域（Python agent），走 /agent 前缀；按请求覆盖 baseURL 以复用鉴权/刷新拦截器 */
const AGENT_BASE = { baseURL: "/agent" };

/** 获取知识库列表 */
export const getKnowledgeBaseList = () => {
  return http.request<any>("get", "/knowledge/bases/list", AGENT_BASE);
};

/** 创建知识库 */
export const createKnowledgeBase = (data?: object) => {
  return http.request<any>("post", "/knowledge/bases/create", {
    ...AGENT_BASE,
    data
  });
};

/** 获取知识库文档列表 */
export const getKnowledgeDocumentList = (knowledgeBaseId: number) => {
  return http.request<any>("get", "/knowledge/documents/list", {
    ...AGENT_BASE,
    params: { knowledgeBaseId }
  });
};

/** 上传文档到知识库 */
export const uploadKnowledgeDocument = (
  knowledgeBaseId: number,
  title: string | undefined,
  file: File
) => {
  const formData = new FormData();
  formData.append("knowledgeBaseId", String(knowledgeBaseId));
  if (title) formData.append("title", title);
  formData.append("file", file);
  return http.request<any>("post", "/knowledge/documents/upload", {
    ...AGENT_BASE,
    data: formData,
    headers: { "Content-Type": "multipart/form-data" }
  });
};

/** 获取任务列表 */
export const getKnowledgeTaskList = (
  knowledgeBaseId: number,
  documentId?: number
) => {
  return http.request<any>("get", "/knowledge/tasks/list", {
    ...AGENT_BASE,
    params: { knowledgeBaseId, documentId }
  });
};

// ==================== RAG 检索与问答 ====================

export type ChunkHitVO = {
  chunkId: number;
  documentId: number;
  documentTitle: string;
  chunkIndex: number;
  content: string;
  relevanceScore: number;
};

export type RagSearchResultVO = {
  hits: ChunkHitVO[];
  totalHits: number;
};

export type RagAnswerVO = {
  answer: string;
  references: ChunkHitVO[];
  referenceCount: number;
};

/** 检索知识库切片 */
export const searchKnowledgeChunks = (
  knowledgeBaseId: number,
  query: string,
  topK?: number
) => {
  return http.request<any>("get", "/knowledge/search", {
    ...AGENT_BASE,
    params: { knowledgeBaseId, query, topK: topK ?? 5 }
  });
};

/** RAG 问答 */
export const askRag = (data: {
  knowledgeBaseId: number;
  query: string;
  topK?: number;
}) => {
  return http.request<any>("post", "/knowledge/rag/ask", {
    ...AGENT_BASE,
    data
  });
};
