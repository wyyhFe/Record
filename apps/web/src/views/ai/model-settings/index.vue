<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { showFailToast, showSuccessToast } from 'vant'

import {
  deleteAiProvider,
  fetchAiProviderModels,
  fetchAiProviders,
  saveAiProvider,
  setDefaultAiProvider,
  testAiProvider
} from '@/api/ai'
import type { AiModelOption, AiProviderProtocol, AiProviderVO } from '@/api/ai'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import LineIcon from '@/components/ui/LineIcon.vue'

interface ProviderForm {
  id: number | null
  name: string
  protocol: AiProviderProtocol
  baseUrl: string
  apiKey: string
  chatModel: string
  /** 视觉模型（拍照 OCR 用，留空表示不支持看图） */
  visionModel: string
  embeddingModel: string
  isDefault: boolean
}

const PROTOCOL_OPTIONS: { label: string; value: AiProviderProtocol }[] = [
  { label: 'OpenAI 兼容', value: 'openai-compatible' },
  { label: 'Anthropic', value: 'anthropic' }
]

const providers = ref<AiProviderVO[]>([])
const loading = ref(false)
const showForm = ref(false)
const saving = ref(false)
const fetchingModels = ref(false)
const testing = ref(false)
const modelOptions = ref<AiModelOption[]>([])
const form = ref<ProviderForm>(emptyForm())

function emptyForm(): ProviderForm {
  return {
    id: null,
    name: '',
    protocol: 'openai-compatible',
    baseUrl: '',
    apiKey: '',
    chatModel: '',
    visionModel: '',
    embeddingModel: '',
    isDefault: false
  }
}

async function loadProviders(): Promise<void> {
  loading.value = true
  try {
    providers.value = await fetchAiProviders()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '供应商加载失败')
  } finally {
    loading.value = false
  }
}

function openCreate(): void {
  form.value = emptyForm()
  modelOptions.value = []
  showForm.value = true
}

function openEdit(provider: AiProviderVO): void {
  form.value = {
    id: provider.id,
    name: provider.name,
    protocol: provider.protocol,
    baseUrl: provider.baseUrl,
    apiKey: '',
    chatModel: provider.chatModel ?? '',
    visionModel: provider.visionModel ?? '',
    embeddingModel: provider.embeddingModel ?? '',
    isDefault: provider.isDefault === true
  }
  modelOptions.value = (provider.models ?? []).map((model) => ({
    id: model.id,
    name: model.name
  }))
  showForm.value = true
}

/** 点击「拉取模型」：草稿用 baseUrl+apiKey，已存可仅用 providerId */
async function onFetchModels(): Promise<void> {
  if (form.value.baseUrl.trim() === '') {
    showFailToast('请先填写 Base URL')
    return
  }
  if (form.value.id === null && form.value.apiKey.trim() === '') {
    showFailToast('新供应商需填写 API Key 才能拉取模型')
    return
  }
  fetchingModels.value = true
  try {
    modelOptions.value = await fetchAiProviderModels({
      providerId: form.value.id ?? undefined,
      protocol: form.value.protocol,
      baseUrl: form.value.baseUrl.trim(),
      apiKey: form.value.apiKey.trim() || undefined
    })
    if (modelOptions.value.length === 0) {
      showFailToast('未拉取到模型，请检查 Base URL 与 Key')
    }
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '拉取模型失败')
  } finally {
    fetchingModels.value = false
  }
}

async function onSave(): Promise<void> {
  const target = form.value
  if (target.name.trim() === '') {
    showFailToast('请填写供应商名称')
    return
  }
  if (target.baseUrl.trim() === '') {
    showFailToast('请填写 Base URL')
    return
  }
  if (target.id === null && target.apiKey.trim() === '') {
    showFailToast('新供应商需填写 API Key')
    return
  }
  saving.value = true
  try {
    await saveAiProvider({
      id: target.id,
      name: target.name.trim(),
      protocol: target.protocol,
      baseUrl: target.baseUrl.trim(),
      apiKey: target.apiKey.trim() || undefined,
      chatModel: target.chatModel.trim() || undefined,
      visionModel: target.visionModel.trim() || undefined,
      embeddingModel: target.embeddingModel.trim() || undefined,
      isDefault: target.isDefault
    })
    showSuccessToast(target.id === null ? '已添加' : '已保存')
    showForm.value = false
    await loadProviders()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '保存失败')
  } finally {
    saving.value = false
  }
}

async function onSetDefault(provider: AiProviderVO): Promise<void> {
  try {
    await setDefaultAiProvider(provider.id)
    await loadProviders()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '设置默认失败')
  }
}

async function onDelete(provider: AiProviderVO): Promise<void> {
  try {
    await deleteAiProvider(provider.id)
    await loadProviders()
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '删除失败')
  }
}

async function onTest(provider: AiProviderVO): Promise<void> {
  testing.value = true
  try {
    const result = await testAiProvider({
      providerId: provider.id,
      chatModel: provider.chatModel ?? undefined
    })
    if (result.ok) {
      showSuccessToast(`连通正常 · ${result.latencyMs}ms`)
    } else {
      showFailToast(result.error || '连通失败')
    }
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '测试失败')
  } finally {
    testing.value = false
  }
}

onMounted(loadProviders)
</script>

<template>
  <div class="page-shell--flat flex h-screen flex-col">
    <AppNavbar title="模型设置">
      <template #right>
        <button type="button" class="nav-icon-btn pressable" @click="openCreate">
          <LineIcon name="plus" :size="21" />
        </button>
      </template>
    </AppNavbar>

    <div class="flex-1 overflow-y-auto px-4 pb-4">
      <van-loading v-if="loading" class="py-16" vertical>加载中…</van-loading>

      <div v-else-if="providers.length === 0" class="mt-16 text-center text-caption text-ink-3">
        还没有模型供应商，点右上角添加
      </div>

      <div v-else class="mt-3 flex flex-col gap-3">
        <div
          v-for="provider in providers"
          :key="provider.id"
          class="rounded-large border border-line bg-surface p-3.5 shadow-card"
        >
          <div class="flex items-center justify-between">
            <div class="flex items-center gap-2">
              <span class="text-body font-medium">{{ provider.name }}</span>
              <span
                v-if="provider.isDefault === true"
                class="rounded bg-primary-soft px-1.5 py-0.5 text-[11px] text-primary"
              >
                默认
              </span>
              <span
                class="rounded bg-page px-1.5 py-0.5 text-[11px] text-ink-3"
              >
                {{ provider.protocol === 'anthropic' ? 'Anthropic' : 'OpenAI' }}
              </span>
            </div>
            <LineIcon name="ai" :size="18" class="text-ink-3" />
          </div>

          <p class="mt-1.5 truncate text-[12px] text-ink-3">{{ provider.baseUrl }}</p>
          <p class="mt-0.5 text-[12px] text-ink-3">
            模型：{{ provider.chatModel || '未选择' }}
            <span v-if="provider.keyHint"> · Key {{ provider.keyHint }}</span>
          </p>

          <div class="mt-2.5 flex flex-wrap gap-2">
            <AppButton size="small" variant="soft" @click="openEdit(provider)">编辑</AppButton>
            <AppButton
              v-if="provider.scope === 'USER' && provider.isDefault !== true"
              size="small"
              variant="outline"
              @click="onSetDefault(provider)"
            >
              设默认
            </AppButton>
            <AppButton size="small" variant="ghost" :loading="testing" @click="onTest(provider)">
              测试
            </AppButton>
            <AppButton
              v-if="provider.scope === 'USER'"
              size="small"
              variant="danger"
              @click="onDelete(provider)"
            >
              删除
            </AppButton>
          </div>
        </div>
      </div>
    </div>

    <!-- 新建 / 编辑弹层 -->
    <van-popup v-model:show="showForm" position="bottom" round class="provider-form-popup">
      <div class="flex max-h-[86vh] flex-col">
        <div class="flex items-center justify-between px-4 pt-4 pb-2">
          <span class="text-body font-medium">
            {{ form.id === null ? '添加供应商' : '编辑供应商' }}
          </span>
          <button type="button" class="nav-icon-btn pressable" @click="showForm = false">
            <LineIcon name="close" :size="18" />
          </button>
        </div>

        <div class="flex-1 overflow-y-auto px-4 pb-4">
          <label class="form-label">名称</label>
          <input v-model="form.name" class="form-input" placeholder="如 OpenCode / DeepSeek" />

          <label class="form-label">协议</label>
          <select v-model="form.protocol" class="form-input">
            <option v-for="opt in PROTOCOL_OPTIONS" :key="opt.value" :value="opt.value">
              {{ opt.label }}
            </option>
          </select>

          <label class="form-label">Base URL</label>
          <input
            v-model="form.baseUrl"
            class="form-input"
            placeholder="如 https://api.example.com/v1"
          />

          <label class="form-label">
            API Key
            <span v-if="form.id !== null" class="text-ink-4">（留空沿用旧 Key）</span>
          </label>
          <input
            v-model="form.apiKey"
            class="form-input"
            type="password"
            placeholder="sk-..."
          />

          <div class="mt-3 flex items-center gap-2">
            <AppButton
              size="small"
              variant="soft"
              :loading="fetchingModels"
              @click="onFetchModels"
            >
              <template #icon>
                <LineIcon name="refresh" :size="14" />
              </template>
              拉取模型
            </AppButton>
            <span v-if="modelOptions.length > 0" class="text-[12px] text-ink-3">
              已拉取 {{ modelOptions.length }} 个
            </span>
          </div>

          <label class="form-label">对话模型</label>
          <select v-model="form.chatModel" class="form-input" :disabled="modelOptions.length === 0">
            <option value="">请先拉取模型</option>
            <option v-for="opt in modelOptions" :key="opt.id" :value="opt.id">
              {{ opt.name }}
            </option>
          </select>

          <label class="form-label">视觉模型（可选，拍照记账用）</label>
          <input
            v-model="form.visionModel"
            class="form-input"
            placeholder="留空表示该供应商不支持看图"
          />

          <label class="form-label">向量化模型（可选）</label>
          <select
            v-model="form.embeddingModel"
            class="form-input"
            :disabled="modelOptions.length === 0"
          >
            <option value="">不使用</option>
            <option v-for="opt in modelOptions" :key="opt.id" :value="opt.id">
              {{ opt.name }}
            </option>
          </select>

          <label class="mt-3 flex items-center gap-2 text-body">
            <van-checkbox v-model="form.isDefault" shape="square" />
            设为默认供应商
          </label>
        </div>

        <div class="border-t border-line px-4 py-3 pb-safe">
          <AppButton block size="large" variant="main" :loading="saving" @click="onSave">
            保存
          </AppButton>
        </div>
      </div>
    </van-popup>
  </div>
</template>

<style scoped>
.nav-icon-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  color: var(--color-ink);
}
.form-label {
  display: block;
  margin: 12px 0 6px;
  font-size: 13px;
  color: var(--color-ink-3);
}
.form-input {
  width: 100%;
  height: 42px;
  padding: 0 12px;
  border: 1px solid var(--color-line);
  border-radius: 10px;
  background: var(--color-page);
  font-size: 14px;
  color: var(--color-ink);
  outline: none;
}
.form-input:disabled {
  opacity: 0.6;
}
</style>
