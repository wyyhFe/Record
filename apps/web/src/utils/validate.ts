/**
 * 表单校验规则的唯一真源（与 admin / 后端保持一致）。
 *
 * 对应后端注解：
 * - 密码 RegisterRequest / ChangePasswordRequest / PasswordResetRequest
 *   @Pattern(^(?=.*[A-Za-z])(?=.*\d)\S{8,32}$)
 * - 手机号 RegisterRequest / PasswordForgotRequest @Pattern(^1\d{10}$)
 */

/** 密码：8-32 位且同时包含字母和数字 */
export const PASSWORD_PATTERN = /^(?=.*[A-Za-z])(?=.*\d)\S{8,32}$/

/** 手机号：1 开头共 11 位 */
export const PHONE_PATTERN = /^1\d{10}$/

/** 密码不合法时的提示文案 */
export const PASSWORD_MESSAGE = '密码需 8~32 位，且同时包含字母和数字'

/** 校验密码，不合法返回提示文案，合法返回空串 */
export function checkPassword(value: string): string {
  if (!value) return '请输入密码'
  return PASSWORD_PATTERN.test(value) ? '' : PASSWORD_MESSAGE
}

/** 校验手机号，不合法返回提示文案，合法返回空串 */
export function checkPhone(value: string): string {
  if (!value) return '请输入手机号'
  return PHONE_PATTERN.test(value) ? '' : '请输入正确的手机号'
}
