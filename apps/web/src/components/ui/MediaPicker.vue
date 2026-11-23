<script setup lang="ts">
import { ref, watch } from 'vue'
import { showFailToast } from 'vant'
import type { UploaderFileListItem } from 'vant'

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

async function onAfterRead(item: UploaderFileListItem | UploaderFileListItem[]) {
  const items = Array.isArray(item) ? item : [item]
  for (const current of items) {
    try {
      if (!current.file) {
        continue
      }
      assertImageFile(current.file)
      current.status = 'uploading'
      current.message = '上传中'
      current.url = await uploadToOss(current.file, props.dir)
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
