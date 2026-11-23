<script setup lang="ts">
import { computed, ref, watch } from 'vue'

import { assertImageFile, ossUrl, toRelativePath, uploadToOss } from '@/utils/oss'

interface PickItem {
  url: string
  status: 'done' | 'uploading' | 'failed'
  message?: string
  file?: File
}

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

const fileList = ref<PickItem[]>([])

watch(
  () => props.modelValue,
  (urls) => {
    const current = fileList.value.filter((item) => item.status === 'done').map((item) => item.url)
    const incoming = urls.map((path) => ossUrl(path))
    if (incoming.join('|') !== current.join('|')) {
      fileList.value = incoming.map((url) => ({ url, status: 'done' }))
    }
  },
  { immediate: true }
)

const fileInput = ref<HTMLInputElement | null>(null)
const disabled = computed(() => props.readonly || fileList.value.length >= props.max)

function pick(): void {
  if (disabled.value) return
  fileInput.value?.click()
}

async function onFilesChange(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const files = Array.from(input.files ?? [])
  input.value = ''
  for (const file of files) {
    if (fileList.value.filter((i) => i.status === 'done').length >= props.max) break
    const item: PickItem = { url: '', status: 'uploading', message: '上传中', file }
    fileList.value.push(item)
    try {
      assertImageFile(file)
      item.url = await uploadToOss(file, props.dir)
      item.status = 'done'
      item.message = ''
    } catch (error) {
      item.status = 'failed'
      item.message = error instanceof Error ? error.message : '上传失败'
    }
  }
  syncUrls()
}

function remove(index: number): void {
  if (props.readonly) return
  fileList.value.splice(index, 1)
  syncUrls()
}

function syncUrls(): void {
  const paths = fileList.value
    .filter((item) => item.status === 'done' && item.url)
    .map((item) => toRelativePath(item.url) ?? '')
  if (paths.join('|') !== props.modelValue.join('|')) {
    emit('update:modelValue', paths)
  }
}
</script>

<template>
  <div class="flex flex-wrap gap-2.5">
    <div v-for="(item, index) in fileList" :key="item.url" class="relative">
      <img :src="item.url" class="h-[84px] w-[84px] rounded-small object-cover" alt="" />
      <span
        v-if="item.status === 'uploading'"
        class="absolute inset-0 flex items-center justify-center rounded-small bg-ink/40 text-caption text-white"
      >{{ item.message }}</span>
      <span
        v-if="item.status === 'failed'"
        class="absolute inset-0 flex items-center justify-center rounded-small bg-danger-soft text-caption text-danger"
      >失败</span>
      <button
        v-if="!readonly"
        type="button"
        class="del-btn"
        @click="remove(index)"
      >×</button>
    </div>
    <button
      v-if="!readonly && fileList.length < max"
      type="button"
      class="add-btn"
      @click="pick"
    >＋</button>
    <input
      ref="fileInput"
      type="file"
      accept="image/*"
      multiple
      class="hidden"
      @change="onFilesChange"
    />
  </div>
</template>

<style scoped>
.del-btn {
  position: absolute;
  top: -6px;
  right: -6px;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 18px;
  height: 18px;
  font-size: 12px;
  line-height: 1;
  color: #fff;
  background: var(--color-ink-2);
  border: none;
  border-radius: 50%;
  cursor: pointer;
}

.add-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 84px;
  height: 84px;
  font-size: 26px;
  color: var(--color-ink-3);
  background: var(--color-surface-soft);
  border: 1px dashed var(--color-line-strong);
  border-radius: 10px;
  cursor: pointer;
}

.add-btn:hover {
  color: var(--color-primary);
  border-color: var(--color-primary);
}
</style>
