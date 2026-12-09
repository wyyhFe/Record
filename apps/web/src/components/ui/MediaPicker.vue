<script setup lang="ts">
import { ref, watch } from 'vue'
import { showFailToast } from 'vant'
import type { UploaderFileListItem } from 'vant'
import imageCompression from 'browser-image-compression'

import { assertImageFile, ossUrl, toRelativePath, uploadToOss } from '@/utils/oss'

const props = withDefaults(
  defineProps<{
    modelValue: string[]
    /** OSS 目录前缀，如 diary/2026、checkin */
    dir?: string
    max?: number
    /** 只读态（详情页复用，纯预览网格） */
    readonly?: boolean
  }>(),
  { dir: 'images', max: 9, readonly: false }
)

const emit = defineEmits<{ 'update:modelValue': [urls: string[]] }>()

const fileList = ref<UploaderFileListItem[]>([])

watch(
  () => props.modelValue,
  (urls) => {
    const current = fileList.value.filter((item) => item.status === 'done').map((item) => item.url)
    const incoming = urls.map((path) => ossUrl(path))
    if (incoming.join('|') !== current.join('|')) {
      fileList.value = incoming.map((url) => ({ url, isImage: true, status: 'done' }))
    }
  },
  { immediate: true }
)

/** 只压超过 2MB 的大图（手机原图），长边 ≤2048、质量 0.85，预览画质基本无损 */
const COMPRESS_THRESHOLD = 2 * 1024 * 1024

async function compressIfNeeded(file: File): Promise<File> {
  if (file.size <= COMPRESS_THRESHOLD) {
    return file
  }
  try {
    return await imageCompression(file, {
      maxSizeMB: 1.5,
      maxWidthOrHeight: 2048,
      initialQuality: 0.85,
      useWebWorker: true,
      fileType: file.type
    })
  } catch {
    // HEIC 等浏览器解码不了的格式：回退原图，交给 OSS 原样存
    return file
  }
}

async function onAfterRead(item: UploaderFileListItem | UploaderFileListItem[]) {
  const items = Array.isArray(item) ? item : [item]
  for (const current of items) {
    try {
      if (!current.file) {
        continue
      }
      const origin = current.file
      assertImageFile(origin)
      current.status = 'uploading'
      current.message = origin.size > COMPRESS_THRESHOLD ? '压缩中' : '上传中'
      const file = await compressIfNeeded(origin)
      current.message = '上传中'
      current.url = await uploadToOss(file, props.dir)
      current.status = 'done'
      current.message = ''
    } catch (error) {
      current.status = 'failed'
      current.message = '上传失败'
      showFailToast(error instanceof Error ? error.message : '图片上传失败')
    }
  }
  syncUrls()
}

function onFileListChange() {
  syncUrls()
}

function syncUrls() {
  const paths = fileList.value
    .filter((item) => item.status === 'done' && item.url)
    .map((item) => toRelativePath(item.url as string) ?? '')
  if (paths.join('|') !== props.modelValue.join('|')) {
    emit('update:modelValue', paths)
  }
}
</script>

<template>
  <van-uploader
    v-model="fileList"
    accept="image/*"
    multiple
    :max-count="max"
    :readonly="readonly"
    :deletable="!readonly"
    :after-read="onAfterRead"
    @update:model-value="onFileListChange"
  />
</template>
