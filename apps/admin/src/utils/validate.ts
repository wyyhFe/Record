/**
 * 表单校验规则的唯一真源。
 *
 * 全部与后端 DTO 注解保持一致，改这里等于改全局，禁止在各页面里另写正则：
 * - 密码：RegisterRequest / ChangePasswordRequest / PasswordResetRequest
 *   @Pattern(^(?=.*[A-Za-z])(?=.*\d)\S{8,32}$) —— 8-32 位且同时包含字母和数字
 * - 手机号：RegisterRequest / PasswordForgotRequest
 *   @Pattern(^1\d{10}$)
 * - 昵称 / 签名长度：与 V1__baseline.sql 字段长度一致（VARCHAR(64) / VARCHAR(255)）
 */

/** 密码：8-32 位且同时包含字母和数字 */
export const PASSWORD_PATTERN = /^(?=.*[A-Za-z])(?=.*\d)\S{8,32}$/;

/** 手机号：1 开头共 11 位 */
export const PHONE_PATTERN = /^1\d{10}$/;

/** 密码不合法时的提示文案（与后端 message 措辞一致） */
export const PASSWORD_MESSAGE = "密码须为 8-32 位且同时包含字母和数字";

/** 昵称最大长度，对齐 sys_user.nickname VARCHAR(64) */
export const NICKNAME_MAX = 64;

/** 个性签名最大长度，对齐 sys_user.signature VARCHAR(255) */
export const SIGNATURE_MAX = 255;

/** 校验密码，不合法返回提示文案，合法返回空串 */
export function checkPassword(value: string): string {
  if (!value) return "请输入密码";
  return PASSWORD_PATTERN.test(value) ? "" : PASSWORD_MESSAGE;
}

/** 校验手机号，不合法返回提示文案，合法返回空串 */
export function checkPhone(value: string): string {
  if (!value) return "请输入手机号";
  return PHONE_PATTERN.test(value) ? "" : "请输入正确的手机号";
}
