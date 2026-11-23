/**
 * 图片预览统一入口（PC 原生实现，替代移动端 Vant ImagePreview）。
 * 日记详情 / 打卡历史 / 媒体选择器共用（>2 处，收敛于此）。
 * PC 下用 window.open 打开大图（浏览器原生查看器）。
 */
export function previewImages(urls: string[], startPosition = 0): void {
  if (urls.length === 0) {
    return
  }
  const target = urls[Math.min(Math.max(startPosition, 0), urls.length - 1)]
  if (target) {
    window.open(target, '_blank', 'noopener')
  }
}
