/**
 * 浏览器定位收敛：日记编辑「定位」与首页天气共用，避免两处各写一遍回调 + 错误码判断。
 * 失败统一 reject 成带文案的 Error，调用方按需 toast 或静默兜底。
 */
export function currentPosition(timeout = 8000): Promise<GeolocationPosition> {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) {
      reject(new Error('当前浏览器不支持定位'))
      return
    }
    navigator.geolocation.getCurrentPosition(resolve, () => reject(new Error('定位失败，请检查权限')), {
      timeout
    })
  })
}
