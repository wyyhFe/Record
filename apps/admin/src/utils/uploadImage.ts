import { message } from "@/utils/message";
import { assertImageFile, uploadToOss } from "@/utils/oss";

/**
 * 编辑器图片上传：校验 + 直传 OSS + 失败提示，返回编辑器可直接嵌入的完整 URL。
 * 日记、文章两个编辑页共用，避免各写一遍 try/catch 与提示文案。
 */
export async function uploadEditorImage(
  file: File,
  dir: string
): Promise<string> {
  try {
    assertImageFile(file);
    return await uploadToOss(file, dir);
  } catch (error) {
    const text = error instanceof Error ? error.message : "图片上传失败";
    message(text, { type: "error" });
    throw error;
  }
}
