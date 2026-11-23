/**
 * 图片预览统一入口（van showImagePreview 包装）。
 * 日记详情 / 打卡历史 / 媒体选择器共用（>2 处，收敛于此）。
 */
export function previewImages(urls: string[], startPosition = 0): void {
  if (urls.length === 0) {
    return
  }
  void import('vant').then(({ showImagePreview }) => {
    showImagePreview({ images: urls, startPosition, closeable: true })
  })
}
