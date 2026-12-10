<script setup lang="ts">
import { computed, onMounted, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ArrowLeft, Search } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import LrPage from "@/components/lr/LrPage.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import LrIcon from "@/components/lr/LrIcon.vue";
import {
  getKnowledgeBaseList,
  searchKnowledgeChunks,
  askRag,
  type ChunkHitVO
} from "@/api/knowledge";

defineOptions({ name: "KnowledgeRag" });

const route = useRoute();
const router = useRouter();

const bases = ref<any[]>([]);
const baseId = ref<number | string>(
  route.query.id ? Number(route.query.id) : ""
);
const baseName = computed(
  () =>
    String(route.query.name || "") ||
    bases.value.find(item => String(item.id) === String(baseId.value))?.name ||
    "知识库"
);
const query = ref("");
const topK = ref(5);
const asking = ref(false);
const searching = ref(false);
const answer = ref("");
const sources = ref<ChunkHitVO[]>([]);
const hits = ref<ChunkHitVO[]>([]);
const mode = ref<"answer" | "search">("answer");

async function loadBases() {
  const { code, data } = await getKnowledgeBaseList();
  if (code === 0) {
    bases.value = data ?? [];
    if (!baseId.value && bases.value.length) baseId.value = bases.value[0].id;
  }
}

async function ask() {
  if (!baseId.value || !query.value.trim()) {
    message("选择知识库并输入问题", { type: "warning" });
    return;
  }
  mode.value = "answer";
  asking.value = true;
  answer.value = "";
  sources.value = [];
  try {
    const {
      code,
      data,
      message: msg
    } = await askRag({
      knowledgeBaseId: Number(baseId.value),
      query: query.value.trim(),
      topK: topK.value
    });
    if (code === 0) {
      answer.value = data?.answer ?? "";
      sources.value = data?.sources ?? [];
    } else {
      message(userFacingError(msg, "问答失败，请稍后重试"), { type: "error" });
    }
  } finally {
    asking.value = false;
  }
}

async function search() {
  if (!baseId.value || !query.value.trim()) {
    message("选择知识库并输入关键词", { type: "warning" });
    return;
  }
  mode.value = "search";
  searching.value = true;
  hits.value = [];
  try {
    const {
      code,
      data,
      message: msg
    } = await searchKnowledgeChunks(
      Number(baseId.value),
      query.value.trim(),
      topK.value
    );
    if (code === 0) hits.value = data?.hits ?? [];
    else
      message(userFacingError(msg, "检索失败，请稍后重试"), { type: "error" });
  } finally {
    searching.value = false;
  }
}

onMounted(loadBases);
</script>

<template>
  <LrPage
    title="知识问答"
    description="先检索知识库切片，再基于命中内容生成回答；回答里的引用可以逐条核对。"
    accent="var(--lr-knowledge)"
  >
    <template #actions>
      <el-button :icon="ArrowLeft" @click="router.push('/knowledge/list')">
        返回知识库
      </el-button>
    </template>

    <section class="lr-surface rag-panel">
      <div class="rag-toolbar">
        <el-select
          v-model="baseId"
          placeholder="选择知识库"
          style="width: 220px"
        >
          <el-option
            v-for="base in bases"
            :key="base.id"
            :label="base.name"
            :value="base.id"
          />
        </el-select>
        <span class="lr-muted" style="font-size: 12px">Top K</span>
        <el-input-number
          v-model="topK"
          :min="1"
          :max="20"
          controls-position="right"
          style="width: 100px"
        />
        <span class="lr-toolbar-spacer" />
        <span class="lr-muted" style="font-size: 12px">
          当前知识库：{{ baseName }}
        </span>
      </div>

      <div class="rag-query">
        <el-input
          v-model="query"
          type="textarea"
          :rows="3"
          placeholder="例如：这份资料里对睡眠的建议有哪些？"
          @keydown.ctrl.enter="ask"
        />
        <div class="rag-actions">
          <span class="lr-muted" style="font-size: 11.5px"
            >Ctrl + Enter 生成回答</span
          >
          <span style="flex: 1" />
          <el-button :icon="Search" :loading="searching" @click="search">
            只看检索
          </el-button>
          <el-button
            v-perms="'knowledge:rag:ask'"
            type="primary"
            :loading="asking"
            @click="ask"
          >
            生成回答
          </el-button>
        </div>
      </div>

      <div class="rag-result">
        <template v-if="mode === 'answer'">
          <div v-if="!answer && !asking" class="lr-empty">
            <div class="lr-empty-icon">
              <LrIcon name="ep:chat-search" :size="20" />
            </div>
            <div class="lr-empty-title">等待提问</div>
            <p class="lr-empty-desc">
              选择知识库，输入问题，系统会先检索再回答。
            </p>
          </div>
          <div v-else v-loading="asking" class="rag-answer">
            <div class="rag-answer-body">{{ answer }}</div>
            <div v-if="sources.length" class="rag-sources">
              <div
                class="lr-strong"
                style="font-size: 12.5px; margin-bottom: 8px"
              >
                引用片段（{{ sources.length }}）
              </div>
              <div
                v-for="source in sources"
                :key="source.chunkId"
                class="rag-source"
              >
                <div class="rag-source-head">
                  <span class="lr-strong" style="font-size: 12px">
                    {{ source.documentTitle || `文档 ${source.documentId}` }} ·
                    片段 {{ source.chunkIndex }}
                  </span>
                  <span class="lr-muted lr-num" style="font-size: 11px">
                    相关度 {{ Number(source.relevanceScore ?? 0).toFixed(3) }}
                  </span>
                </div>
                <p class="rag-source-text">{{ source.content }}</p>
              </div>
            </div>
          </div>
        </template>

        <template v-else>
          <LrEmpty
            v-if="hits.length === 0"
            title="没有命中切片"
            description="换一个关键词，或降低 Top K 后再试。"
          />
          <div v-else class="rag-sources">
            <div
              class="lr-strong"
              style="font-size: 12.5px; margin-bottom: 8px"
            >
              命中 {{ hits.length }} 个片段
            </div>
            <div v-for="hit in hits" :key="hit.chunkId" class="rag-source">
              <div class="rag-source-head">
                <span class="lr-strong" style="font-size: 12px">
                  {{ hit.documentTitle || `文档 ${hit.documentId}` }} · 片段
                  {{ hit.chunkIndex }}
                </span>
                <span class="lr-muted lr-num" style="font-size: 11px">
                  相关度 {{ Number(hit.relevanceScore ?? 0).toFixed(3) }}
                </span>
              </div>
              <p class="rag-source-text">{{ hit.content }}</p>
            </div>
          </div>
        </template>
      </div>
    </section>
  </LrPage>
</template>

<style scoped lang="scss">
.rag-panel {
  overflow: hidden;
}

.rag-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  padding: 14px 18px;
  border-bottom: 1px solid var(--lr-line);
}

.rag-query {
  padding: 18px;
  border-bottom: 1px solid var(--lr-line);
}

.rag-actions {
  display: flex;
  gap: 8px;
  align-items: center;
  margin-top: 10px;
}

.rag-result {
  min-height: 280px;
  padding: 18px;
}

.rag-answer-body {
  min-height: 80px;
  font-size: 14px;
  line-height: 1.95;
  color: var(--lr-ink);
  white-space: pre-wrap;
}

.rag-sources {
  margin-top: 18px;
}

.rag-source {
  padding: 12px 14px;
  margin-bottom: 8px;
  background: var(--lr-surface-2);
  border: 1px solid var(--lr-line);
  border-radius: 10px;
}

.rag-source-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
}

.rag-source-text {
  margin: 6px 0 0;
  font-size: 12.5px;
  line-height: 1.8;
  color: var(--lr-ink-2);
  white-space: pre-wrap;
}
</style>
