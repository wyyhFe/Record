import { isNative } from './detect'

/**
 * 拍照/选图抽象（B0 只落 Web 分支骨架；@capacitor/camera 原生分支在 B5 批次接入）。
 * Web 分支用 <input type="file" capture="environment">，移动浏览器可直接唤起相机。
 */

export interface CapturedPhoto {
  /** 原始 File（用于 OSS 直传表单） */
  file: File
  /** 本地预览 URL（URL.createObjectURL；用毕由调用方 revoke） */
  previewUrl: string
}

/**
 * 唤起拍照/选图。用户在系统弹层取消时 resolve null。
 * @param source 'camera' 优先唤起相机；'gallery' 优先相册
 */
export function takePhoto(source: 'camera' | 'gallery' = 'camera'): Promise<CapturedPhoto | null> {
  if (isNative()) {
    // TODO(B5): 接线 @capacitor/camera（Camera.getPhoto → webPath 转 File）
    return Promise.resolve(null)
  }
  return new Promise((resolve) => {
    const input = document.createElement('input')
    input.type = 'file'
    input.accept = 'image/*'
    if (source === 'camera') {
      input.capture = 'environment'
    }
    input.style.display = 'none'
    let settled = false
    const finish = (value: CapturedPhoto | null): void => {
      if (settled) {
        return
      }
      settled = true
      input.remove()
      resolve(value)
    }
    input.addEventListener('change', () => {
      const file = input.files?.[0]
      if (!file) {
        finish(null)
        return
      }
      finish({ file, previewUrl: URL.createObjectURL(file) })
    })
    // 取消时 change 不触发：监听窗口焦点回归兜底（用户从相机/相册返回页面）
    window.addEventListener(
      'focus',
      () => {
        window.setTimeout(() => {
          if (!input.files?.length) {
            finish(null)
          }
        }, 300)
      },
      { once: true }
    )
    document.body.appendChild(input)
    input.click()
  })
}
