<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { showFailToast, showLoadingToast, showSuccessToast, closeToast } from 'vant'

import { ApiError } from '@/api/request'
import { fetchAiTagSuggestions } from '@/api/ai'
import {
  createTag,
  createTagFromTemplate,
  deleteTag,
  fetchTagTemplates,
  fetchUserTags
} from '@/api/tag'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import EmptyState from '@/components/ui/EmptyState.vue'
import SegTabs from '@/components/ui/SegTabs.vue'
import { TagModule } from '@/constants/enums'
import type { TagItem } from '@/types/domain'
import { confirmAction } from '@/utils/dialog'

const moduleOptions = [
  { label: '日记标签', value: TagModule.DIARY },
  { label: '记账标签', value: TagModule.LEDGER }
] as const

const moduleType = ref<number>(TagModule.DIARY)
const myTags = ref<TagItem[]>([])
const templates = ref<TagItem[]>([])
const loading = ref(false)
const creating = ref(false)
const newName = ref('')

// AI 推荐标签
const aiTags = ref<string[]>([])
const aiLoading = ref(false)

async function load(): Promise<void> {
  loading.value = true
  try {
    const [mine, all] = await Promise.all([
      fetchUserTags(moduleType.value),
      fetchTagTemplates(moduleType.value)
    ])
    myTags.value = mine
    templates.value = all
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onGenerateAiTags(): Promise<void> {
  aiLoading.value = true
  showLoadingToast({ message: 'AI 生成中…', forbidClick: true, duration: 0 })
  try {
    const existing = myTags.value.map((t) => t.name)
    const res = await fetchAiTagSuggestions({ moduleType: moduleType.value, existingTags: existing })
    aiTags.value = res.tags ?? []
    if (aiTags.value.length === 0) {
      showFailToast('AI 没有给出推荐，请重试')
    }
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : 'AI 生成失败')
  } finally {
    closeToast()
    aiLoading.value = false
  }
}

async function onAddAiTag(name: string): Promise<void> {
  try {
    await createTag({ name, moduleType: moduleType.value })
    showSuccessToast('已添加')
    aiTags.value = aiTags.value.filter((t) => t !== name)
    await load()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '添加失败')
  }
}

async function onAddFromTemplate(template: TagItem): Promise<void> {
  try {
    await createTagFromTemplate(template.id, moduleType.value)
    showSuccessToast('已添加')
    await load()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '添加失败')
  }
}

async function onCreate(): Promise<void> {
  if (newName.value.trim().length === 0) {
    showFailToast('请输入标签名')
    return
  }
  try {
    await createTag({ name: newName.value.trim(), moduleType: moduleType.value })
    showSuccessToast('已创建')
    creating.value = false
    newName.value = ''
    await load()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '创建失败')
  }
}

async function onDelete(id: string): Promise<void> {
  const ok = await confirmAction({
    title: '删除标签',
    message: '删除后日记/流水上的该标签也会移除',
    confirmText: '删除',
    danger: true
  })
  if (!ok) {
    return
  }
  try {
    await deleteTag(id)
    showSuccessToast('已删除')
    await load()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '删除失败')
  }
}

function onChangeModule(value: number): void {
  moduleType.value = value
  aiTags.value = []
  void load()
}

onMounted(load)
</script>

<template>
  <div class="page-shell--flat">
    <AppNavbar title="标签管理">
      <template #right>
        <AppButton variant="soft" size="small" @click="creating = true">+ 新建</AppButton>
      </template>
    </AppNavbar>

    <SegTabs :model-value="moduleType" :options="[...moduleOptions]" @update:model-value="onChangeModule" />

    <div v-if="loading" class="py-16 text-center text-caption text-ink-3">加载中…</div>

    <template v-else>
      <section class="mt-3">
        <h3 class="section-title mb-2">我的标签</h3>
        <EmptyState v-if="myTags.length === 0" emoji="🏷️" title="还没有标签" />
        <div v-else class="flex flex-wrap gap-2">
          <div
            v-for="tag in myTags"
            :key="tag.id"
            class="flex items-center gap-1 rounded-full border border-line bg-surface px-3 py-1"
          >
            <span class="text-caption text-ink">{{ tag.name }}</span>
            <button
              type="button"
              class="pressable text-meta text-ink-3"
              aria-label="删除标签"
              @click="onDelete(tag.id)"
            >
              ✕
            </button>
          </div>
        </div>
      </section>

      <section class="mt-5">
        <div class="mb-2 flex items-center justify-between">
          <h3 class="section-title">AI 推荐标签</h3>
          <AppButton
            variant="soft"
            size="small"
            :loading="aiLoading"
            @click="onGenerateAiTags"
          >
            {{ aiTags.length === 0 ? '✨ 生成' : '换一批' }}
          </AppButton>
        </div>
        <p v-if="aiTags.length === 0" class="text-meta text-ink-3">
          点「生成」，AI 根据当前模块推荐一批好用的标签
        </p>
        <div v-else class="flex flex-wrap gap-2">
          <AppButton
            v-for="name in aiTags"
            :key="name"
            variant="outline"
            size="small"
            @click="onAddAiTag(name)"
          >
            + {{ name }}
          </AppButton>
        </div>
      </section>

      <section class="mt-5 pb-8">
        <h3 class="section-title mb-2">推荐标签</h3>
        <div class="flex flex-wrap gap-2">
          <AppButton
            v-for="item in templates"
            :key="item.id"
            variant="outline"
            size="small"
            @click="onAddFromTemplate(item)"
          >
            + {{ item.name }}
          </AppButton>
        </div>
      </section>
    </template>

    <van-popup v-model:show="creating" position="bottom" round>
      <div class="sheet">
        <div class="sheet-hairline" />
        <h3 class="sheet-title mb-4">新建标签</h3>
        <input
          v-model="newName"
          class="field-input"
          type="text"
          maxlength="12"
          placeholder="如：旅行"
        />
        <div class="mt-4 flex gap-3">
          <AppButton variant="ghost" block @click="creating = false">取消</AppButton>
          <AppButton block @click="onCreate">创建</AppButton>
        </div>
      </div>
    </van-popup>
  </div>
</template>

<style scoped>
.field-input {
  width: 100%;
  padding: 13px 16px;
  font-size: 15px;
  color: var(--color-ink);
  background: var(--color-surface-soft);
  border: 1px solid var(--color-line);
  border-radius: 14px;
  outline: none;
}

.field-input::placeholder {
  color: var(--color-ink-4);
}
</style>
