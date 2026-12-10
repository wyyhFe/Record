<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref } from "vue";
import { Promotion } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { useTheme } from "@/composables/useTheme";
import MarkdownPreview from "@/components/markdown-editor/MarkdownPreview.vue";
import {
  createAiConversation,
  fetchAiConversationMessages,
  fetchAiConversations,
  streamAiChat
} from "@/api/ai";

defineOptions({ name: "MeAi" });

const { isDark } = useTheme();

type Bubble = { role: "user" | "assistant"; content: string };

const conversationId = ref("");
const bubbles = ref<Bubble[]>([]);
const draft = ref("");
const sending = ref(false);
const loading = ref(false);
const scrollRef = ref<HTMLElement | null>(null);

let aborter: { abort: () => void } | null = null;

async function ensureConversation(): Promise<string> {
  if (conversationId.value) return conversationId.value;
  const { code, data } = await fetchAiConversations();
  if (code === 0 && (data ?? []).length) {
    conversationId.value = String(data[0].id);
    return conversationId.value;
  }
  const created = await createAiConversation({});
  if (created.code !== 0 || !created.data) {
    throw new Error(created.message || "无法创建会话");
  }
  conversationId.value = String(created.data.id);
  return conversationId.value;
}

async function loadHistory() {
  loading.value = true;
  try {
    const { code, data } = await fetchAiConversations();
    if (code !== 0 || !(data ?? []).length) return;
    conversationId.value = String(data[0].id);
    const res = await fetchAiConversationMessages(conversationId.value);
    if (res.code === 0) {
      bubbles.value = (res.data ?? [])
        .filter(item => item.role === "user" || item.role === "assistant")
        .map(item => ({
          role: item.role as "user" | "assistant",
          content: item.content ?? ""
        }));
      await scrollToBottom();
    }
  } catch {
    // 会话列表拿不到就当新会话，不挡聊天
  } finally {
    loading.value = false;
  }
}

async function scrollToBottom() {
  await nextTick();
  const el = scrollRef.value;
  if (el) el.scrollTop = el.scrollHeight;
}

async function send() {
  const text = draft.value.trim();
  if (!text || sending.value) return;
  sending.value = true;
  draft.value = "";
  bubbles.value.push({ role: "user", content: text });
  const reply: Bubble = { role: "assistant", content: "" };
  bubbles.value.push(reply);
  await scrollToBottom();

  try {
    const id = await ensureConversation();
    aborter = streamAiChat({
      conversationId: id,
      message: text,
      onChunk: chunk => {
        reply.content += chunk;
        scrollToBottom();
      },
      onDone: () => {
        sending.value = false;
        aborter = null;
      },
      onError: err => {
        sending.value = false;
        aborter = null;
        message(err, { type: "error" });
        if (!reply.content) reply.content = `（对话失败：${err}）`;
      }
    });
  } catch (error: any) {
    sending.value = false;
    message(error?.message ?? "发起对话失败", { type: "error" });
  }
}

function stop() {
  aborter?.abort();
  aborter = null;
  sending.value = false;
}

onMounted(loadHistory);
onBeforeUnmount(() => aborter?.abort());
</script>

<template>
  <div class="uc-page ai-page">
    <div class="uc-page-head">
      <div>
        <h1 class="uc-title">AI 助手</h1>
        <p class="uc-subtitle">问点什么，或者让它帮你看看这段时间的记录。</p>
      </div>
    </div>

    <div ref="scrollRef" v-loading="loading" class="ai-stream">
      <div v-if="!bubbles.length" class="uc-card uc-empty">
        <div class="uc-empty-title">还没有对话</div>
        <p class="uc-empty-desc">试着问「这周我记了哪些事」。</p>
      </div>

      <div
        v-for="(bubble, index) in bubbles"
        :key="index"
        class="ai-bubble"
        :class="bubble.role === 'user' ? 'is-user' : 'is-ai'"
      >
        <MarkdownPreview
          v-if="bubble.role === 'assistant'"
          :content="bubble.content || '…'"
          :dark="isDark"
        />
        <div v-else class="ai-user-text">{{ bubble.content }}</div>
      </div>
    </div>

    <div class="ai-composer">
      <el-input
        v-model="draft"
        type="textarea"
        :rows="2"
        resize="none"
        placeholder="输入问题，Enter 发送，Shift+Enter 换行"
        @keydown.enter.exact.prevent="send"
      />
      <div class="ai-composer-actions">
        <el-button v-if="sending" round @click="stop">停止</el-button>
        <el-button
          type="primary"
          round
          :icon="Promotion"
          :loading="sending"
          :disabled="!draft.trim()"
          @click="send"
        >
          发送
        </el-button>
      </div>
    </div>
  </div>
</template>

<style scoped lang="scss">
.ai-page {
  display: flex;
  flex-direction: column;
  height: 100%;
  min-height: 0;
}

.ai-stream {
  flex: 1;
  min-height: 0;
  padding-right: 4px;
  overflow: auto;
}

.ai-bubble {
  max-width: 760px;
  margin-bottom: 14px;
  border-radius: var(--lr-radius);
}

.ai-bubble.is-user {
  margin-left: auto;
  width: fit-content;
  max-width: 70%;
  padding: 10px 14px;
  color: #fff;
  background: var(--lr-primary);
}

.ai-user-text {
  font-size: 13.5px;
  line-height: 1.7;
  white-space: pre-wrap;
}

.ai-bubble.is-ai {
  padding: 4px 16px;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
}

.ai-bubble.is-ai :deep(.markdown-preview) {
  padding: 12px 0;
}

.ai-composer {
  display: flex;
  gap: 10px;
  align-items: flex-end;
  padding-top: 12px;
  margin-top: 8px;
  border-top: 1px solid var(--lr-line);
}

.ai-composer-actions {
  display: flex;
  gap: 8px;
}
</style>
