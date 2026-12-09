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
    return takeNativePhoto(source)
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

/**
 * 原生分支：@capacitor/camera 动态 import（H5 包体零负担）。
 * getPhoto 返回 webPath（本地文件 URL），fetch 后转成 File 供 OSS 直传表单使用。
 */
async function takeNativePhoto(source: 'camera' | 'gallery'): Promise<CapturedPhoto | null> {
  try {
    const { Camera, CameraResultType, CameraSource } = await import('@capacitor/camera')
    const photo = await Camera.getPhoto({
      quality: 80,
      // 限制长边，避免原图过大（小票识别 1280 足够）
      width: 1280,
      allowEditing: false,
      resultType: CameraResultType.Uri,
      source: source === 'camera' ? CameraSource.Camera : CameraSource.Photos
    })
    if (!photo.webPath) {
      return null
    }
    const response = await fetch(photo.webPath)
    const blob = await response.blob()
    const file = new File([blob], `photo.${photo.format || 'jpg'}`, {
      type: blob.type || `image/${photo.format || 'jpeg'}`
    })
    return { file, previewUrl: photo.webPath }
  } catch {
    // 用户取消 / 权限拒绝 / 插件缺失都按"没拍到"处理
    return null
  }
}
