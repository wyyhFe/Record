<script setup lang="ts">
import { computed, onMounted, reactive, ref } from "vue";
import { useRouter } from "vue-router";
import { Plus, Refresh, Search } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import LrPage from "@/components/lr/LrPage.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import LrIcon from "@/components/lr/LrIcon.vue";
import {
  getKnowledgeBaseList,
  createKnowledgeBase,
  type KnowledgeBaseVO
} from "@/api/knowledge";

defineOptions({ name: "KnowledgeBase" });

const router = useRouter();
const loading = ref(false);
const bases = ref<KnowledgeBaseVO[]>([]);
const keyword = ref("");

const filtered = computed(() =>
  bases.value.filter(
    item =>
      !keyword.value.trim() ||
      (item.name || "").includes(keyword.value.trim()) ||
      (item.code || "").includes(keyword.value.trim())
  )
);

async function load() {
  loading.value = true;
  try {
    const { code, data } = await getKnowledgeBaseList();
    if (code === 0) bases.value = data ?? [];
  } finally {
    loading.value = false;
  }
}

const dialogVisible = ref(false);
const saving = ref(false);
const form = reactive({
  name: "",
  code: "",
  description: "",
  visibility: "PRIVATE"
});

function openCreate() {
  form.name = "";
  form.code = "";
  form.description = "";
  form.visibility = "PRIVATE";
  dialogVisible.value = true;
}

async function save() {
  if (!form.name.trim()) {
    message("请填写知识库名称", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    const { code, message: msg } = await createKnowledgeBase({
      name: form.name.trim(),
      code: form.code.trim() || undefined,
      description: form.description || undefined,
      visibility: form.visibility
    });
    if (code === 0) {
      message("知识库已创建", { type: "success" });
      dialogVisible.value = false;
      load();
    } else {
      message(userFacingError(msg, "创建失败，请稍后重试"), { type: "error" });
    }
  } finally {
    saving.value = false;
  }
}

function openDocuments(base: KnowledgeBaseVO) {
  router.push({
    path: "/knowledge/detail",
    query: { id: String(base.id), name: base.name }
  });
}

function openRag(base: KnowledgeBaseVO) {
  router.push({
    path: "/knowledge/rag",
    query: { id: String(base.id), name: base.name }
  });
}

onMounted(load);
</script>

<template>
  <LrPage
    title="知识库"
    description="文档进入知识库后会被整理并建立索引，供知识问答检索使用。"
    accent="var(--lr-knowledge)"
  >
    <section class="lr-surface">
      <div class="lr-toolbar">
        <el-input
          v-model="keyword"
          placeholder="搜索名称或编码"
          clearable
          style="width: 220px"
        >
          <template #prefix
            ><el-icon><Search /></el-icon
          ></template>
        </el-input>
        <el-button :icon="Refresh" :loading="loading" @click="load"
          >刷新</el-button
        >
        <span class="lr-toolbar-spacer" />
        <span class="lr-muted lr-num" style="font-size: 12px">
          共 {{ filtered.length }} 个知识库
        </span>
        <el-button
          v-perms="'knowledge:base:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新建知识库
        </el-button>
      </div>

      <div v-loading="loading" style="padding: 18px">
        <LrEmpty
          v-if="filtered.length === 0"
          title="还没有知识库"
          description="建一个知识库，再上传 PDF、Markdown 或文本资料。"
        >
          <template #action>
            <el-button
              v-perms="'knowledge:base:create'"
              type="primary"
              @click="openCreate"
            >
              新建知识库
            </el-button>
          </template>
        </LrEmpty>

        <div v-else class="kb-grid">
          <article v-for="base in filtered" :key="base.id" class="kb-card">
            <div class="kb-card-head">
              <span class="kb-tile">
                <LrIcon name="ep:collection" :size="18" />
              </span>
              <span
                class="lr-chip"
                :style="{
                  '--chip-color':
                    base.status === 'ACTIVE' ? '#0e9f6e' : 'var(--lr-ink-2)',
                  '--chip-bg':
                    base.status === 'ACTIVE'
                      ? 'rgb(14 159 110 / 10%)'
                      : 'var(--lr-surface-soft)'
                }"
              >
                {{ base.status === "ACTIVE" ? "启用" : base.status || "—" }}
              </span>
            </div>
            <h3 class="kb-name">{{ base.name }}</h3>
            <div class="kb-code lr-num">{{ base.code || "未设置编码" }}</div>
            <p class="kb-desc">{{ base.description || "还没有描述" }}</p>
            <div class="kb-foot">
              <span class="lr-muted" style="font-size: 11.5px">
                {{ base.visibility === "PUBLIC" ? "公开" : "私有" }}
              </span>
              <span style="display: flex; gap: 4px">
                <el-button link type="primary" @click="openDocuments(base)">
                  文档
                </el-button>
                <el-button link type="primary" @click="openRag(base)">
                  问答
                </el-button>
              </span>
            </div>
          </article>
        </div>
      </div>
    </section>

    <el-dialog v-model="dialogVisible" title="新建知识库" width="460px">
      <el-form label-position="top">
        <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px">
          <el-form-item label="名称" required>
            <el-input
              v-model="form.name"
              maxlength="60"
              placeholder="例如：健康笔记"
            />
          </el-form-item>
          <el-form-item label="编码">
            <el-input
              v-model="form.code"
              maxlength="40"
              placeholder="可选，英文标识"
            />
          </el-form-item>
        </div>
        <el-form-item label="说明">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="3"
            maxlength="200"
            placeholder="这个知识库放什么内容"
          />
        </el-form-item>
        <el-form-item label="可见范围">
          <el-select v-model="form.visibility" style="width: 100%">
            <el-option label="私有" value="PRIVATE" />
            <el-option label="公开" value="PUBLIC" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">
          创建知识库
        </el-button>
      </template>
    </el-dialog>
  </LrPage>
</template>

<style scoped lang="scss">
.kb-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.kb-card {
  display: flex;
  flex-direction: column;
  padding: 18px 18px 12px;
  border: 1px solid var(--lr-line);
  border-radius: 12px;
  transition:
    border-color 140ms ease,
    box-shadow 140ms ease;
}

.kb-card:hover {
  border-color: rgb(79 70 229 / 28%);
  box-shadow: 0 12px 26px -22px rgb(20 23 42 / 30%);
}

.kb-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.kb-tile {
  display: grid;
  place-items: center;
  width: 34px;
  height: 34px;
  color: var(--lr-knowledge);
  background: rgb(14 165 233 / 10%);
  border-radius: 10px;
}

.kb-name {
  margin: 12px 0 0;
  font-size: 15.5px;
  font-weight: 600;
  color: var(--lr-ink);
}

.kb-code {
  margin-top: 4px;
  font-size: 11.5px;
  color: var(--lr-ink-3);
}

.kb-desc {
  display: -webkit-box;
  margin: 10px 0 0;
  overflow: hidden;
  font-size: 12.5px;
  line-height: 1.7;
  color: var(--lr-ink-2);
  -webkit-box-orient: vertical;
  -webkit-line-clamp: 2;
}

.kb-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-top: 12px;
  margin-top: auto;
  border-top: 1px solid var(--lr-line);
}

@media (width <= 1200px) {
  .kb-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (width <= 760px) {
  .kb-grid {
    grid-template-columns: 1fr;
  }
}
</style>
