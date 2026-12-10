<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { useRoute, useRouter } from "vue-router";
import { ArrowLeft, Refresh, Upload } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { formatDateTime } from "@/utils/format";
import LrPage from "@/components/lr/LrPage.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import {
  getKnowledgeDocumentList,
  getKnowledgeTaskList,
  uploadKnowledgeDocument
} from "@/api/knowledge";

defineOptions({ name: "KnowledgeDetail" });

const route = useRoute();
const router = useRouter();

const baseId = computed(() => Number(route.query.id || 0));
const baseName = computed(() => String(route.query.name || "知识库"));

const loading = ref(false);
const documents = ref<any[]>([]);
const tasks = ref<any[]>([]);

async function load() {
  if (!baseId.value) return;
  loading.value = true;
  try {
    const [docRes, taskRes] = await Promise.all([
      getKnowledgeDocumentList(baseId.value),
      getKnowledgeTaskList(baseId.value)
    ]);
    if (docRes.code === 0) documents.value = docRes.data ?? [];
    if (taskRes.code === 0) tasks.value = taskRes.data ?? [];
  } finally {
    loading.value = false;
  }
}

const dialogVisible = ref(false);
const uploading = ref(false);
const form = reactive({
  title: "",
  file: null as File | null
});

function openUpload() {
  form.title = "";
  form.file = null;
  dialogVisible.value = true;
}

function onFileChange(event: Event) {
  const input = event.target as HTMLInputElement;
  form.file = input.files?.[0] ?? null;
  if (form.file && !form.title) {
    form.title = form.file.name.replace(/\.[^.]+$/, "");
  }
}

async function submitUpload() {
  if (!form.file) {
    message("请选择要上传的文件", { type: "warning" });
    return;
  }
  uploading.value = true;
  try {
    const { code, message: msg } = await uploadKnowledgeDocument(
      baseId.value,
      form.title || undefined,
      form.file
    );
    if (code === 0) {
      message("文档已上传，正在切片建索引", { type: "success" });
      dialogVisible.value = false;
      load();
    } else {
      message(userFacingError(msg, "上传失败，请稍后重试"), { type: "error" });
    }
  } finally {
    uploading.value = false;
  }
}

function statusText(status?: string) {
  const map: Record<string, string> = {
    READY: "就绪",
    PROCESSING: "处理中",
    PENDING: "排队中",
    FAILED: "失败"
  };
  return map[status ?? ""] ?? status ?? "—";
}

onMounted(load);
</script>

<template>
  <LrPage
    :title="`文档 · ${baseName}`"
    description="上传后系统会自动解析、切片并建立检索索引；失败原因会显示在列表里。"
    accent="var(--lr-knowledge)"
  >
    <template #actions>
      <el-button :icon="ArrowLeft" @click="router.push('/knowledge/list')">
        返回知识库
      </el-button>
      <el-button :icon="Refresh" :loading="loading" @click="load"
        >刷新</el-button
      >
      <el-button
        v-perms="'knowledge:doc:upload'"
        type="primary"
        :icon="Upload"
        @click="openUpload"
      >
        上传文档
      </el-button>
    </template>

    <section class="lr-surface">
      <div class="lr-toolbar">
        <span class="lr-strong" style="font-size: 13px">文档</span>
        <span class="lr-muted lr-num" style="font-size: 12px"
          >{{ documents.length }} 份</span
        >
        <span class="lr-toolbar-spacer" />
        <span class="lr-muted lr-num" style="font-size: 12px">
          切片任务 {{ tasks.length }} 个
        </span>
      </div>

      <div class="lr-table-wrap">
        <el-table v-loading="loading" :data="documents">
          <template #empty>
            <LrEmpty
              title="还没有文档"
              description="上传 PDF、Markdown 或 TXT，系统会自动切片。"
            >
              <template #action>
                <el-button
                  v-perms="'knowledge:doc:upload'"
                  type="primary"
                  @click="openUpload"
                >
                  上传文档
                </el-button>
              </template>
            </LrEmpty>
          </template>
          <el-table-column label="标题" min-width="220">
            <template #default="{ row }">
              <span class="lr-strong">{{ row.title || row.fileName }}</span>
              <div class="lr-muted" style="margin-top: 2px; font-size: 11.5px">
                {{ row.fileName || row.sourceType }}
              </div>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <span
                class="lr-chip"
                :style="{
                  '--chip-color':
                    row.status === 'READY'
                      ? '#0e9f6e'
                      : row.status === 'FAILED'
                        ? '#e5484d'
                        : '#d97706',
                  '--chip-bg':
                    row.status === 'READY'
                      ? 'rgb(14 159 110 / 10%)'
                      : row.status === 'FAILED'
                        ? 'rgb(229 72 77 / 10%)'
                        : '#fff3e0'
                }"
              >
                {{ statusText(row.status) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="切片数" width="90" align="right">
            <template #default="{ row }">
              <span class="lr-num lr-strong">{{ row.chunkCount ?? 0 }}</span>
            </template>
          </el-table-column>
          <el-table-column
            label="失败原因"
            min-width="200"
            show-overflow-tooltip
          >
            <template #default="{ row }">
              <span class="lr-muted" style="font-size: 12px">{{
                row.lastError || "—"
              }}</span>
            </template>
          </el-table-column>
          <el-table-column label="上传时间" width="160">
            <template #default="{ row }">
              <span class="lr-muted lr-num" style="font-size: 12px">
                {{ formatDateTime(row.createdAt) }}
              </span>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </section>

    <section v-if="tasks.length" class="lr-surface" style="margin-top: 14px">
      <div class="lr-toolbar">
        <span class="lr-strong" style="font-size: 13px">切片任务</span>
        <span class="lr-muted" style="font-size: 11.5px">最近的任务状态</span>
      </div>
      <div class="lr-table-wrap">
        <el-table :data="tasks">
          <el-table-column label="任务" width="100">
            <template #default="{ row }">
              <span class="lr-muted">{{ row.taskType || "—" }}</span>
            </template>
          </el-table-column>
          <el-table-column label="文档 ID" width="140">
            <template #default="{ row }">
              <span class="lr-num lr-muted">{{ row.documentId }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <span class="lr-muted">{{ statusText(row.status) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="重试" width="80" align="right">
            <template #default="{ row }">
              <span class="lr-num lr-muted">{{ row.retryCount ?? 0 }}</span>
            </template>
          </el-table-column>
          <el-table-column label="错误" min-width="220" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="lr-muted" style="font-size: 12px">{{
                row.lastError || "—"
              }}</span>
            </template>
          </el-table-column>
          <el-table-column label="开始时间" width="160">
            <template #default="{ row }">
              <span class="lr-muted lr-num" style="font-size: 12px">
                {{ formatDateTime(row.startedAt) }}
              </span>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </section>

    <el-dialog v-model="dialogVisible" title="上传文档" width="440px">
      <el-form label-position="top">
        <el-form-item label="标题">
          <el-input v-model="form.title" placeholder="默认使用文件名" />
        </el-form-item>
        <el-form-item label="文件">
          <input type="file" @change="onFileChange" />
          <div class="lr-muted" style="margin-top: 6px; font-size: 12px">
            支持 PDF、Markdown、TXT 等文本类文件。
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="uploading" @click="submitUpload">
          上传
        </el-button>
      </template>
    </el-dialog>
  </LrPage>
</template>
