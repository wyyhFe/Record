<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { Plus, Upload } from "@element-plus/icons-vue";
import dayjs from "dayjs";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import LrIcon from "@/components/lr/LrIcon.vue";
import {
  getKnowledgeBaseList,
  createKnowledgeBase,
  getKnowledgeDocumentList,
  uploadKnowledgeDocument,
  askRag
} from "@/api/knowledge";

defineOptions({ name: "MeKnowledge" });

const loading = ref(false);
const bases = ref<any[]>([]);
const selectedId = ref<number | string>("");
const documents = ref<any[]>([]);
const docLoading = ref(false);

const selectedBase = computed(() =>
  bases.value.find(item => String(item.id) === String(selectedId.value))
);

async function loadBases() {
  loading.value = true;
  try {
    const { code, data } = await getKnowledgeBaseList();
    if (code === 0) {
      bases.value = data ?? [];
      if (!selectedId.value && bases.value.length) {
        selectedId.value = bases.value[0].id;
      }
    }
  } finally {
    loading.value = false;
  }
}

async function loadDocuments() {
  if (!selectedId.value) {
    documents.value = [];
    return;
  }
  docLoading.value = true;
  try {
    const { code, data } = await getKnowledgeDocumentList(
      Number(selectedId.value)
    );
    if (code === 0) documents.value = data ?? [];
  } finally {
    docLoading.value = false;
  }
}

async function selectBase(base: any) {
  selectedId.value = base.id;
  await loadDocuments();
}

// ==================== 新建知识库 ====================

const baseDialog = ref(false);
const baseSaving = ref(false);
const baseForm = reactive({
  name: "",
  description: "",
  visibility: 1
});

function openBaseCreate() {
  baseForm.name = "";
  baseForm.description = "";
  baseForm.visibility = 1;
  baseDialog.value = true;
}

async function saveBase() {
  if (!baseForm.name.trim()) {
    message("请填写知识库名称", { type: "warning" });
    return;
  }
  baseSaving.value = true;
  try {
    const { code, message: msg } = await createKnowledgeBase({
      name: baseForm.name.trim(),
      description: baseForm.description || undefined,
      visibility: baseForm.visibility
    });
    if (code === 0) {
      message("知识库已创建", { type: "success" });
      baseDialog.value = false;
      await loadBases();
    } else {
      message(userFacingError(msg, "创建失败，请稍后重试"), { type: "error" });
    }
  } finally {
    baseSaving.value = false;
  }
}

// ==================== 上传文档 ====================

const uploadDialog = ref(false);
const uploading = ref(false);
const uploadForm = reactive({
  title: "",
  file: null as File | null
});

function openUpload() {
  if (!selectedId.value) {
    message("先选择或创建一个知识库", { type: "warning" });
    return;
  }
  uploadForm.title = "";
  uploadForm.file = null;
  uploadDialog.value = true;
}

function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement;
  uploadForm.file = input.files?.[0] ?? null;
  if (uploadForm.file && !uploadForm.title) {
    uploadForm.title = uploadForm.file.name.replace(/\.[^.]+$/, "");
  }
}

async function submitUpload() {
  if (!uploadForm.file) {
    message("请选择要上传的文件", { type: "warning" });
    return;
  }
  uploading.value = true;
  try {
    const { code, message: msg } = await uploadKnowledgeDocument(
      Number(selectedId.value),
      uploadForm.title || undefined,
      uploadForm.file
    );
    if (code === 0) {
      message("文档已上传，正在整理", { type: "success" });
      uploadDialog.value = false;
      loadDocuments();
    } else {
      message(userFacingError(msg, "上传失败，请稍后重试"), { type: "error" });
    }
  } finally {
    uploading.value = false;
  }
}

// ==================== 问答 ====================

const question = ref("");
const asking = ref(false);
const answer = ref("");
const sources = ref<any[]>([]);

const DOC_STATUS_LABELS: Record<number, string> = {
  1: "排队中",
  2: "解析中",
  3: "就绪",
  4: "失败"
};

async function ask() {
  if (!selectedId.value || !question.value.trim()) {
    message("先选择知识库并输入问题", { type: "warning" });
    return;
  }
  asking.value = true;
  answer.value = "";
  sources.value = [];
  try {
    const {
      code,
      data,
      message: msg
    } = await askRag({
      knowledgeBaseId: Number(selectedId.value),
      query: question.value.trim(),
      topK: 5
    });
    if (code === 0) {
      answer.value = data?.answer ?? "";
      sources.value = data?.references ?? [];
    } else {
      message(userFacingError(msg, "问答失败，请稍后重试"), { type: "error" });
    }
  } finally {
    asking.value = false;
  }
}

onMounted(async () => {
  await loadBases();
  await loadDocuments();
});
</script>

<template>
  <div class="uc-page">
    <div class="uc-page-head">
      <div>
        <p class="uc-subtitle">
          把读过的资料整理成可检索的文档，再让 AI 帮你找答案。
        </p>
      </div>
      <div class="lr-row lr-gap-10">
        <el-button round :icon="Upload" @click="openUpload">上传文档</el-button>
        <el-button type="primary" round :icon="Plus" @click="openBaseCreate">
          新建知识库
        </el-button>
      </div>
    </div>

    <div v-loading="loading" class="uc-grid">
      <section class="uc-card uc-span-4">
        <div class="uc-card-pad">
          <div class="uc-card-head">
            <div class="uc-card-title">
              <LrIcon name="ep:collection" :size="16" />
              知识库
            </div>
            <span class="lr-muted lr-num" style="font-size: 11.5px">
              {{ bases.length }}
            </span>
          </div>
          <div
            v-if="bases.length === 0"
            class="uc-empty"
            style="padding: 28px 6px"
          >
            <div class="uc-empty-title">还没有知识库</div>
            <p class="uc-empty-desc">建一个知识库，再上传第一份文档。</p>
            <el-button type="primary" round @click="openBaseCreate"
              >新建</el-button
            >
          </div>
          <div v-else class="uc-list">
            <div
              v-for="base in bases"
              :key="base.id"
              class="kb-item"
              :class="{ 'is-active': String(base.id) === String(selectedId) }"
              @click="selectBase(base)"
            >
              <div
                class="uc-icon-tile"
                style="--tile-color: #0ea5e9; --tile-bg: rgb(14 165 233 / 10%)"
              >
                {{ (base.name || "?").slice(0, 1) }}
              </div>
              <div style="min-width: 0">
                <div class="uc-list-title">{{ base.name }}</div>
                <div class="uc-list-meta">
                  {{ base.code || "未设置编码" }}
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      <section v-loading="docLoading" class="uc-card uc-span-8">
        <div class="uc-card-pad">
          <div class="uc-card-head">
            <div class="uc-card-title">
              <LrIcon name="ep:document" :size="16" />
              {{ selectedBase?.name || "文档" }}
            </div>
            <span class="lr-muted lr-num" style="font-size: 11.5px">
              {{ documents.length }} 份文档
            </span>
          </div>

          <div v-if="!selectedId" class="uc-empty" style="padding: 30px 8px">
            <div class="uc-empty-title">先选择一个知识库</div>
            <p class="uc-empty-desc">左侧选择后，这里会显示文档与切片状态。</p>
          </div>
          <div
            v-else-if="documents.length === 0"
            class="uc-empty"
            style="padding: 30px 8px"
          >
            <div class="uc-empty-title">还没有文档</div>
            <p class="uc-empty-desc">
              上传 PDF、Markdown 或文本，系统会自动切片建索引。
            </p>
            <el-button type="primary" round :icon="Upload" @click="openUpload">
              上传文档
            </el-button>
          </div>
          <div v-else class="uc-list">
            <div v-for="doc in documents" :key="doc.id" class="uc-list-row">
              <div
                class="uc-icon-tile"
                style="--tile-color: #0ea5e9; --tile-bg: rgb(14 165 233 / 10%)"
              >
                <LrIcon name="ep:document" :size="17" />
              </div>
              <div style="flex: 1; min-width: 0">
                <div class="uc-list-title">{{ doc.title || doc.fileName }}</div>
                <div class="uc-list-meta">
                  {{ doc.fileName || doc.sourceType }}
                  · {{ doc.chunkCount ?? 0 }} 个切片
                  <template v-if="doc.lastError">
                    · {{ doc.lastError }}</template
                  >
                </div>
              </div>
              <span
                class="uc-pill"
                :style="{
                  '--pill-color': doc.status === 3 ? '#0e9f6e' : '#d97706',
                  '--pill-bg':
                    doc.status === 3 ? 'rgb(14 159 110 / 10%)' : '#fff3e0'
                }"
              >
                {{ DOC_STATUS_LABELS[doc.status] ?? "—" }}
              </span>
              <span class="lr-muted lr-num" style="font-size: 11.5px">
                {{ doc.createdAt ? dayjs(doc.createdAt).format("MM-DD") : "" }}
              </span>
            </div>
          </div>
        </div>
      </section>

      <section class="uc-card uc-span-12">
        <div class="uc-card-pad">
          <div class="uc-card-head">
            <div class="uc-card-title">
              <LrIcon name="ep:chat-search" :size="16" />
              问一问
            </div>
            <span class="lr-muted" style="font-size: 11.5px">
              基于 {{ selectedBase?.name || "所选知识库" }} 检索回答
            </span>
          </div>
          <div style="display: flex; gap: 10px">
            <el-input
              v-model="question"
              placeholder="例如：这份资料里对睡眠的建议有哪些？"
              @keyup.enter="ask"
            />
            <el-button type="primary" round :loading="asking" @click="ask">
              提问
            </el-button>
          </div>
          <div v-if="answer" class="kb-answer">
            <div style="white-space: pre-wrap">{{ answer }}</div>
            <div v-if="sources.length" style="margin-top: 12px">
              <div class="uc-list-meta" style="margin-bottom: 6px">
                引用片段
              </div>
              <div
                v-for="source in sources"
                :key="source.chunkId"
                class="kb-source"
              >
                <div class="lr-strong" style="font-size: 12px">
                  {{ source.documentTitle }} · 片段 {{ source.chunkIndex }}
                </div>
                <div class="uc-list-meta">{{ source.content }}</div>
              </div>
            </div>
          </div>
        </div>
      </section>
    </div>

    <el-dialog v-model="baseDialog" title="新建知识库" width="420px">
      <el-form label-position="top">
        <el-form-item label="名称" required>
          <el-input
            v-model="baseForm.name"
            maxlength="60"
            placeholder="例如：健康笔记"
          />
        </el-form-item>
        <el-form-item label="说明">
          <el-input
            v-model="baseForm.description"
            type="textarea"
            :rows="2"
            maxlength="200"
          />
        </el-form-item>
        <el-form-item label="可见范围">
          <el-select v-model="baseForm.visibility" style="width: 100%">
            <el-option label="仅自己" :value="1" />
            <el-option label="公开" :value="2" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="baseDialog = false">取消</el-button>
        <el-button type="primary" :loading="baseSaving" @click="saveBase">
          创建知识库
        </el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="uploadDialog" title="上传文档" width="440px">
      <el-form label-position="top">
        <el-form-item label="标题">
          <el-input v-model="uploadForm.title" placeholder="默认使用文件名" />
        </el-form-item>
        <el-form-item label="文件">
          <input type="file" @change="onFileChange" />
          <div class="uc-list-meta" style="margin-top: 6px">
            支持 PDF、Markdown、TXT 等文本类文件。
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="uploadDialog = false">取消</el-button>
        <el-button type="primary" :loading="uploading" @click="submitUpload">
          上传
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.kb-item {
  display: flex;
  gap: 12px;
  align-items: center;
  padding: 10px;
  cursor: pointer;
  border-radius: 14px;
  transition: background 140ms ease;
}

.kb-item:hover {
  background: var(--lr-surface-soft);
}

.kb-item.is-active {
  background: rgb(14 165 233 / 8%);
}

.kb-answer {
  padding: 16px;
  margin-top: 14px;
  font-size: 13.5px;
  line-height: 1.85;
  color: var(--lr-ink);
  background: var(--lr-surface-2);
  border-radius: 14px;
}

.kb-source {
  padding: 10px 12px;
  margin-top: 6px;
  background: var(--lr-surface);
  border: 1px solid var(--lr-line);
  border-radius: 10px;
}
</style>
