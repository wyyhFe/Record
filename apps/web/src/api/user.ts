import { request } from '@/api/request'
import type { UserProfile, UserProfileUpdatePayload } from '@/types/domain'

/** 当前用户资料（首页/个人中心共用） */
export function fetchUserProfile() {
  return request<UserProfile>({ url: '/users/profile', method: 'GET' })
}

/** 更新当前用户资料 */
export function updateUserProfile(data: UserProfileUpdatePayload) {
  return request<UserProfile>({ url: '/users/profile/update', method: 'PUT', data })
}
