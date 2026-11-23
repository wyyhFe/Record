<script setup lang="ts">
import { nextTick, onMounted, ref } from 'vue'
import { showFailToast } from 'vant'
import { useRouter } from 'vue-router'

import {
  createAiConversation,
  fetchAiConversationMessages,
  fetchAiConversations,
  streamAiChat
} from '@/api/ai'
import { ApiError } from '@/api/request'
import AppButton from '@/components/ui/AppButton.vue'
import AppNavbar from '@/components/ui/AppNavbar.vue'
import LineIcon from '@/components/ui/LineIcon.vue'
import type { StreamController } from '@/types/domain'

interface ChatLine {
  role: 'user' | 'assistant'
  content: string
}

const router = useRouter()

const conversationId = ref('')
const lines = ref<ChatLine[]>([])
const input = ref('')
const streaming = ref(false)
const loadingHistory = ref(false)
const scroller = ref<HTMLDivElement | null>(null)
let controller: StreamController | null = null

async function scrollToBottom(): Promise<void> {
  await nextTick()
  if (scroller.value) {
    scroller.value.scrollTop = scroller.value.scrollHeight
  }
}

async function loadHistory(): Promise<void> {
  loadingHistory.value = true
  try {
    const conversations = await fetchAiConversations()
    if (conversations.length === 0) {
      return
    }
    conversationId.value = conversations[0].id
    const messages = await fetchAiConversationMessages(conversationId.value)
    lines.value = messages.map((message) => ({
      role: message.role === 'user' ? 'user' : 'assistant',
      content: message.content
    }))
    await scrollToBottom()
  } catch (error) {
    if (error instanceof ApiError && error.code === 0) {
      return
    }
  } finally {
    loadingHistory.value = false
  }
}

async function ensureConversation(): Promise<string> {
  if (conversationId.value !== '') {
    return conversationId.value
  }
  const created = await createAiConversation()
  conversationId.value = created.id
  return created.id
}

async function onSend(): Promise<void> {
  const text = input.value.trim()
  if (text === '' || streaming.value) {
    return
  }
  input.value = ''
  lines.value.push({ role: 'user', content: text })
  const assistantLine: ChatLine = { role: 'assistant', content: '' }
  lines.value.push(assistantLine)
  streaming.value = true
  await scrollToBottom()

  try {
    const id = await ensureConversation()
    controller = streamAiChat({
      conversationId: id,
      message: text,
      onMessage: (chunk) => {
        assistantLine.content += chunk
        void scrollToBottom()
      },
      onDone: () => {
        streaming.value = false
        controller = null
      },
      onError: (message) => {
        showFailToast(message)
        streaming.value = false
        controller = null
      }
    })
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '发送失败')
    lines.value.pop()
    streaming.value = false
  }
}

function onStop(): void {
  controller?.close()
  controller = null
  streaming.value = false
}

onMounted(loadHistory)
</script>

<template>
  <div class="page-shell--flat flex h-screen flex-col">
    <AppNavbar title="AI 助手">
      <template #right>
        <AppButton size="small" variant="soft" @click="router.push('/ai/bill-analysis')">
          <template #icon>
            <LineIcon name="chart" :size="15" />
          </template>
          账单分析
        </AppButton>
      </template>
    </AppNavbar>

    <div ref="scroller" class="flex-1 overflow-y-auto pb-3">
      <van-loading v-if="loadingHistory" class="py-16" vertical>加载中…</van-loading>

      <div v-else class="mt-3 flex flex-col gap-4">
        <p v-if="lines.length === 0" class="mt-8 text-center text-caption text-ink-3">
          和 AI 聊聊你的生活记录、心情或理财想法
        </p>

        <div
          v-for="(line, index) in lines"
          :key="index"
          class="flex gap-2"
          :class="line.role === 'user' ? 'flex-row-reverse' : 'flex-row'"
        >
          <span
            class="flex h-8 w-8 shrink-0 items-center justify-center rounded-full text-[14px]"
            :class="line.role === 'user' ? 'bg-primary-soft' : 'bg-primary-gradient text-white'"
          >
            <template v-if="line.role === 'assistant'">
              <LineIcon name="spark" :size="15" />
            </template>
            <template v-else>🐱</template>
          </span>
          <div
            class="max-w-[78%] whitespace-pre-wrap rounded-large px-3.5 py-2.5 text-[13px] leading-relaxed"
            :class="
              line.role === 'user'
                ? 'bg-primary text-white shadow-btn'
                : 'border border-line bg-surface text-ink shadow-card'
            "
          >
            {{ line.content || '思考中…' }}
          </div>
        </div>
      </div>
    </div>

    <div class="flex items-center gap-2.5 border-t border-line bg-surface px-4 py-2.5 pb-safe">
      <div class="flex h-11 flex-1 items-center rounded-[23px] border border-line bg-page px-4">
        <input
          v-model="input"
          class="w-full bg-transparent text-body outline-none placeholder:text-ink-4"
          placeholder="继续和 AI 聊聊…"
          @keyup.enter="onSend"
        />
      </div>
      <button
        v-if="streaming"
        class="h-11 w-11 shrink-0 rounded-full border border-line text-meta text-danger"
        type="button"
        @click="onStop"
      >
        停
      </button>
      <button
        v-else
        class="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-primary text-white shadow-btn disabled:opacity-50"
        type="button"
        :disabled="input.trim() === ''"
        @click="onSend"
      >
        <LineIcon name="send" :size="18" />
      </button>
    </div>
  </div>
</template>
