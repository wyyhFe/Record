import { fetchUploadPolicy } from "@/api/file";

/**
 * OSS 表单直传（与 H5 apps/web/src/utils/oss.ts 同一套约定）：
 * 业务字段只存相对路径（如 avatar/20261212-xxxx.jpg），展示时用 resolveImage 拼域名。
 */

const MIME_SUFFIX: Record<string, string> = {
  "image/jpeg": ".jpg",
  "image/png": ".png",
  "image/webp": ".webp",
  "image/gif": ".gif"
};

/** 压缩/改名后文件名的后缀可能不准，优先按 MIME 推导 */
function suffixOf(file: File): string {
  const byMime = MIME_SUFFIX[file.type];
  if (byMime) return byMime;
  const dot = file.name.lastIndexOf(".");
  return dot > 0 ? file.name.slice(dot).toLowerCase() : "";
}

/** 上传文件到 OSS，返回完整访问 URL */
export async function uploadToOss(file: File, dir: string): Promise<string> {
  const { code, message, data: policy } = await fetchUploadPolicy(dir, 300);
  if (code !== 0 || !policy) {
    throw new Error(message || "获取上传凭证失败");
  }

  const key = `${policy.dir}/${Date.now()}-${Math.random()
    .toString(36)
    .slice(2, 10)}${suffixOf(file)}`;

  const form = new FormData();
  form.append("key", key);
  form.append("policy", policy.policy);
  form.append("OSSAccessKeyId", policy.accessKeyId);
  form.append("signature", policy.signature);
  form.append("success_action_status", "200");
  form.append("file", file);

  const response = await fetch(policy.host, { method: "POST", body: form });
  if (!response.ok) {
    throw new Error(`上传失败（HTTP ${response.status}）`);
  }
  return `${policy.host}/${key}`;
}

/** 完整 URL → 业务字段可存的相对路径；已是相对路径的原样返回 */
export function toRelativePath(url?: string | null): string | undefined {
  if (!url) return undefined;
  return /^https?:\/\//i.test(url)
    ? url.replace(/^https?:\/\/[^/]+\//i, "")
    : url;
}

/** 图片文件守卫：选文件后统一校验 */
export function assertImageFile(file: File, maxMb = 10): void {
  if (!file.type.startsWith("image/")) {
    throw new Error("只能上传图片文件");
  }
  if (file.size > maxMb * 1024 * 1024) {
    throw new Error(`图片不能超过 ${maxMb}MB`);
  }
}
