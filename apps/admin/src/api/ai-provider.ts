import { http } from "@/utils/http";

// ==================== AI 系统默认供应商（admin） ====================
// 归属 AI 域（Python agent），走 /agent 前缀；按请求覆盖 baseURL 以复用鉴权/刷新拦截器
const AGENT_BASE = { baseURL: "/agent" };

export type AiProviderProtocol = "openai-compatible" | "anthropic";

/** 系统级供应商视图对象 */
export type SystemProviderVO = {
  id: number;
  scope: "SYSTEM";
  name: string;
  protocol: AiProviderProtocol;
  baseUrl: string;
  keyHint: string;
  hasKey: boolean;
  chatModel: string;
  embeddingModel: string;
  embeddingDimensions: number;
  models: { id: string; name: string }[];
  headers: Record<string, string>;
  isDefault: boolean;
  enabled: boolean;
};

/** 拉取到的厂商可选模型 */
export type ModelOption = { id: string; name: string };

/** 系统供应商列表 */
export const getSystemProviderList = () => {
  return http.request<{
    code: number;
    data: SystemProviderVO[];
    message: string;
  }>("get", "/ai/admin/providers", AGENT_BASE);
};

/** 新建/编辑系统供应商（id 为空=新建；apiKey 留空沿用旧 Key） */
export const saveSystemProvider = (data: {
  id?: number | null;
  name: string;
  protocol: AiProviderProtocol;
  baseUrl: string;
  apiKey?: string;
  chatModel?: string;
  embeddingModel?: string;
  embeddingDimensions?: number;
  isDefault?: boolean;
  enabled?: boolean;
}) => {
  return http.request<{
    code: number;
    data: SystemProviderVO;
    message: string;
  }>("post", "/ai/admin/providers", { ...AGENT_BASE, data });
};

/** 删除系统供应商 */
export const deleteSystemProvider = (id: number) => {
  return http.request<{ code: number; data: boolean; message: string }>(
    "delete",
    `/ai/admin/providers/${id}`,
    AGENT_BASE
  );
};

/** 设为系统默认供应商 */
export const setSystemProviderDefault = (id: number) => {
  return http.request<{ code: number; data: boolean; message: string }>(
    "put",
    `/ai/admin/providers/${id}/default`,
    AGENT_BASE
  );
};

/** 拉取厂商可用模型（按协议调 /models）。草稿用 baseUrl+apiKey，已存用 providerId */
export const fetchSystemProviderModels = (data: {
  providerId?: number;
  protocol?: AiProviderProtocol;
  baseUrl?: string;
  apiKey?: string;
}) => {
  return http.request<{ code: number; data: ModelOption[]; message: string }>(
    "post",
    "/ai/admin/providers/models",
    { ...AGENT_BASE, data }
  );
};

/** 连通性测试 */
export const testSystemProvider = (data: {
  providerId?: number;
  protocol?: AiProviderProtocol;
  baseUrl?: string;
  apiKey?: string;
  chatModel?: string;
}) => {
  return http.request<{
    code: number;
    data: {
      ok: boolean;
      latencyMs: number;
      model: string;
      reply: string;
      error: string;
    };
    message: string;
  }>("post", "/ai/admin/providers/test", { ...AGENT_BASE, data });
};
