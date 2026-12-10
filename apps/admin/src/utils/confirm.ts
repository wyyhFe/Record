import { ElMessageBox } from "element-plus";

/** 危险操作二次确认；取消返回 false。 */
export async function confirmAction(
  message: string,
  title = "确认操作",
  confirmText = "确认"
): Promise<boolean> {
  try {
    await ElMessageBox.confirm(message, title, {
      type: "warning",
      confirmButtonText: confirmText,
      cancelButtonText: "取消",
      autofocus: false
    });
    return true;
  } catch {
    return false;
  }
}
