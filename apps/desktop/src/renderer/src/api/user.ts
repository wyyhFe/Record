import { request } from '@/api/request'
import type { Id, PublicUserProfile, UserProfile, UserProfileUpdatePayload } from '@/types/domain'

/** 当前用户资料（首页/个人中心共用） */
export function fetchUserProfile() {
  return request<UserProfile>({ url: '/users/profile', method: 'GET' })
}

/** 更新当前用户资料 */
export function updateUserProfile(data: UserProfileUpdatePayload) {
  return request<UserProfile>({ url: '/users/profile/update', method: 'PUT', data })
}

/** 他人公开主页 */
export function fetchPublicUserProfile(accountId: Id) {
  return request<PublicUserProfile>({ url: `/users/public/${accountId}`, method: 'GET' })
}
