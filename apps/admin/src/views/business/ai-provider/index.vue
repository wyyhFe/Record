<script setup lang="ts">
import { reactive, ref, onMounted } from "vue";
import { Plus, Refresh } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import LrPage from "@/components/lr/LrPage.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import {
  getSystemProviderList,
  saveSystemProvider,
  deleteSystemProvider,
  setSystemProviderDefault,
  fetchSystemProviderModels,
  testSystemProvider,
  type SystemProviderVO,
  type AiProviderProtocol,
  type ModelOption
} from "@/api/ai-provider";

defineOptions({ name: "AiSystemProvider" });

const PROTOCOL_OPTIONS: { label: string; value: AiProviderProtocol }[] = [
  { label: "OpenAI 兼容", value: "openai-compatible" },
  { label: "Anthropic", value: "anthropic" }
];

const loading = ref(false);
const providerList = ref<SystemProviderVO[]>([]);
const dialogVisible = ref(false);
const isEdit = ref(false);
const saving = ref(false);
const fetchingModels = ref(false);
const testing = ref(false);
const modelOptions = ref<ModelOption[]>([]);
const searchName = ref("");

const formData = reactive({
  id: null as number | null,
  name: "",
  protocol: "openai-compatible" as AiProviderProtocol,
  baseUrl: "",
  apiKey: "",
  chatModel: "",
  embeddingModel: "",
  embeddingDimensions: undefined as number | undefined,
  isDefault: false,
  enabled: true
});

async function loadList() {
  loading.value = true;
  try {
    const { data } = await getSystemProviderList();
    providerList.value = data ?? [];
  } finally {
    loading.value = false;
  }
}

function resetForm() {
  formData.id = null;
  formData.name = "";
  formData.protocol = "openai-compatible";
  formData.baseUrl = "";
  formData.apiKey = "";
  formData.chatModel = "";
  formData.embeddingModel = "";
  formData.embeddingDimensions = undefined;
  formData.isDefault = false;
  formData.enabled = true;
  modelOptions.value = [];
}

function openCreate() {
  isEdit.value = false;
  resetForm();
  dialogVisible.value = true;
}

function openEdit(row: SystemProviderVO) {
  isEdit.value = true;
  formData.id = row.id;
  formData.name = row.name;
  formData.protocol = row.protocol;
  formData.baseUrl = row.baseUrl;
  formData.apiKey = "";
  formData.chatModel = row.chatModel || "";
  formData.embeddingModel = row.embeddingModel || "";
  formData.embeddingDimensions = row.embeddingDimensions || undefined;
  formData.isDefault = row.isDefault === true;
  formData.enabled = row.enabled !== false;
  modelOptions.value = (row.models ?? []).map(m => ({
    id: m.id,
    name: m.name
  }));
  dialogVisible.value = true;
}

async function handleFetchModels() {
  if (!formData.baseUrl) {
    message("请先填写 Base URL", { type: "warning" });
    return;
  }
  if (formData.id === null && !formData.apiKey) {
    message("新供应商需填写 API Key 才能拉取模型", { type: "warning" });
    return;
  }
  fetchingModels.value = true;
  try {
    const res = await fetchSystemProviderModels({
      providerId: formData.id ?? undefined,
      protocol: formData.protocol,
      baseUrl: formData.baseUrl,
      apiKey: formData.apiKey || undefined
    });
    // 业务失败（如厂商未提供模型列表接口 code=50012）时，接口仍返回 HTTP 200 信封，
    // 需按 code 分支提示，不能只看 data。
    if (res.code !== 0) {
      modelOptions.value = [];
      message(
        userFacingError(
          res.message,
          "拉取模型失败，请检查 Base URL 与 API Key"
        ),
        { type: "warning" }
      );
      return;
    }
    modelOptions.value = res.data ?? [];
    if (modelOptions.value.length === 0) {
      message("未拉取到模型，请检查 Base URL 与 Key", { type: "warning" });
    } else {
      message(`已拉取 ${modelOptions.value.length} 个模型`, {
        type: "success"
      });
    }
  } finally {
    fetchingModels.value = false;
  }
}

async function handleSave() {
  if (!formData.name) {
    message("请填写供应商名称", { type: "warning" });
    return;
  }
  if (!formData.baseUrl) {
    message("请填写 Base URL", { type: "warning" });
    return;
  }
  if (formData.id === null && !formData.apiKey) {
    message("新供应商需填写 API Key", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    const res = await saveSystemProvider({
      id: formData.id,
      name: formData.name,
      protocol: formData.protocol,
      baseUrl: formData.baseUrl,
      apiKey: formData.apiKey || undefined,
      chatModel: formData.chatModel || undefined,
      embeddingModel: formData.embeddingModel || undefined,
      embeddingDimensions: formData.embeddingDimensions,
      isDefault: formData.isDefault,
      enabled: formData.enabled
    });
    // 后端业务失败仍返回 HTTP 200 信封（code!==0），必须判 code 才能提示真实错误
    if (res.code !== 0) {
      message(userFacingError(res.message, "保存失败，请检查填写内容后重试"), {
        type: "error"
      });
      return;
    }
    message(formData.id === null ? "新增成功" : "保存成功", {
      type: "success"
    });
    dialogVisible.value = false;
    loadList();
  } finally {
    saving.value = false;
  }
}

async function handleSetDefault(row: SystemProviderVO) {
  const res = await setSystemProviderDefault(row.id);
  if (res.code !== 0) {
    message(userFacingError(res.message, "设置默认失败，请稍后重试"), {
      type: "error"
    });
    return;
  }
  message("已设为默认", { type: "success" });
  loadList();
}

async function handleDelete(row: SystemProviderVO) {
  const ok = await confirmAction(
    `删除供应商「${row.name}」后，依赖它的对话与向量化能力会失效。`,
    "删除供应商",
    "删除"
  );
  if (!ok) return;
  const res = await deleteSystemProvider(row.id);
  if (res.code !== 0) {
    message(userFacingError(res.message, "删除失败，请稍后重试"), {
      type: "error"
    });
    return;
  }
  message("已删除", { type: "success" });
  loadList();
}

async function handleTest(row: SystemProviderVO) {
  testing.value = true;
  try {
    const res = await testSystemProvider({
      providerId: row.id,
      chatModel: row.chatModel || undefined
    });
    if (res.code !== 0) {
      message(
        userFacingError(
          res.message,
          "连通测试失败，请检查 Base URL 与 API Key"
        ),
        { type: "error" }
      );
      return;
    }
    const result = res.data;
    if (result?.ok) {
      message(`连通正常 · ${result.latencyMs}ms`, { type: "success" });
    } else {
      message(
        userFacingError(result?.error, "连通失败，请检查 Base URL 与 API Key"),
        { type: "error" }
      );
    }
  } finally {
    testing.value = false;
  }
}

onMounted(() => {
  loadList();
});
</script>

<template>
  <LrPage
    title="模型供应商"
    description="系统级供应商供所有账号的智能对话与知识问答使用；默认供应商只能有一个。"
    accent="var(--lr-ai)"
  >
    <template #actions>
      <el-button :icon="Refresh" :loading="loading" @click="loadList"
        >刷新</el-button
      >
      <el-button
        v-perms="'ai:provider:manage'"
        type="primary"
        :icon="Plus"
        @click="openCreate"
      >
        新增供应商
      </el-button>
    </template>

    <section class="lr-surface">
      <div class="lr-toolbar">
        <el-input
          v-model="searchName"
          placeholder="搜索供应商名称"
          clearable
          style="width: 220px"
        />
        <span class="lr-toolbar-spacer" />
        <span class="lr-muted lr-num" style="font-size: 12px">
          共 {{ providerList.length }} 个
        </span>
      </div>

      <div class="lr-table-wrap">
        <el-table
          v-loading="loading"
          :data="
            providerList.filter(p => !searchName || p.name.includes(searchName))
          "
        >
          <template #empty>
            <LrEmpty
              title="还没有模型供应商"
              description="先配置一家供应商，AI 对话与知识库问答才有可用的模型。"
            />
          </template>
          <el-table-column label="名称" min-width="170">
            <template #default="{ row }">
              <span class="lr-strong">{{ row.name }}</span>
              <span
                class="lr-chip"
                style="margin-left: 8px"
                :style="{
                  '--chip-color':
                    row.protocol === 'anthropic' ? '#8b5cf6' : '#0ea5e9',
                  '--chip-bg':
                    row.protocol === 'anthropic'
                      ? 'rgb(139 92 246 / 10%)'
                      : 'rgb(14 165 233 / 10%)'
                }"
              >
                {{ row.protocol === "anthropic" ? "Anthropic" : "OpenAI 兼容" }}
              </span>
            </template>
          </el-table-column>
          <el-table-column
            label="Base URL"
            min-width="230"
            show-overflow-tooltip
          >
            <template #default="{ row }">
              <span class="lr-muted" style="font-size: 12px">{{
                row.baseUrl
              }}</span>
            </template>
          </el-table-column>
          <el-table-column
            label="对话模型"
            min-width="180"
            show-overflow-tooltip
          >
            <template #default="{ row }">
              <span class="lr-muted">{{ row.chatModel || "—" }}</span>
            </template>
          </el-table-column>
          <el-table-column label="API Key" width="120">
            <template #default="{ row }">
              <span
                class="lr-chip"
                :style="{
                  '--chip-color': row.hasKey ? '#0e9f6e' : '#8c91a3',
                  '--chip-bg': row.hasKey
                    ? 'rgb(14 159 110 / 10%)'
                    : 'var(--lr-surface-soft)'
                }"
              >
                {{ row.hasKey ? row.keyHint || "已配置" : "未配置" }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="140">
            <template #default="{ row }">
              <span
                v-if="row.isDefault"
                class="lr-chip"
                style="--chip-color: #4f46e5; --chip-bg: rgb(79 70 229 / 10%)"
              >
                默认
              </span>
              <span
                class="lr-chip"
                style="margin-left: 4px"
                :style="{
                  '--chip-color': row.enabled ? '#0e9f6e' : '#8c91a3',
                  '--chip-bg': row.enabled
                    ? 'rgb(14 159 110 / 10%)'
                    : 'var(--lr-surface-soft)'
                }"
              >
                {{ row.enabled ? "启用" : "停用" }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="220" fixed="right">
            <template #default="{ row }">
              <el-button
                v-perms="'ai:provider:manage'"
                type="primary"
                link
                @click="openEdit(row as unknown as SystemProviderVO)"
              >
                编辑
              </el-button>
              <el-button
                v-if="!row.isDefault"
                v-perms="'ai:provider:manage'"
                type="success"
                link
                @click="handleSetDefault(row as unknown as SystemProviderVO)"
              >
                设默认
              </el-button>
              <el-button
                :loading="testing"
                type="info"
                link
                @click="handleTest(row as unknown as SystemProviderVO)"
              >
                测试
              </el-button>
              <el-button
                v-perms="'ai:provider:manage'"
                type="danger"
                link
                @click="handleDelete(row as unknown as SystemProviderVO)"
              >
                删除
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </section>

    <!-- 新建/编辑系统供应商 -->
    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑系统供应商' : '新增系统供应商'"
      width="560px"
    >
      <el-form :model="formData" label-width="110px">
        <el-form-item label="名称" required>
          <el-input
            v-model="formData.name"
            placeholder="如 OpenCode / DeepSeek"
          />
        </el-form-item>
        <el-form-item label="协议" required>
          <el-select v-model="formData.protocol" class="w-full!">
            <el-option
              v-for="opt in PROTOCOL_OPTIONS"
              :key="opt.value"
              :label="opt.label"
              :value="opt.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="Base URL" required>
          <el-input
            v-model="formData.baseUrl"
            placeholder="https://api.example.com/v1"
          />
        </el-form-item>
        <el-form-item label="API Key" :required="formData.id === null">
          <el-input
            v-model="formData.apiKey"
            type="password"
            show-password
            :placeholder="isEdit ? '留空沿用旧 Key' : 'sk-...'"
          />
        </el-form-item>
        <el-form-item label="拉取模型">
          <el-button :loading="fetchingModels" @click="handleFetchModels">
            拉取可用模型
          </el-button>
          <span v-if="modelOptions.length" class="ml-2 text-xs text-gray-500">
            已拉取 {{ modelOptions.length }} 个
          </span>
        </el-form-item>
        <el-form-item label="对话模型">
          <!-- allow-create：拉不到模型列表时（厂商未暴露 /models）可直接手填模型名，不留死路 -->
          <el-select
            v-model="formData.chatModel"
            class="w-full!"
            filterable
            allow-create
            clearable
            default-first-option
            :loading="fetchingModels"
            placeholder="拉取后选择，或手动输入模型名"
          >
            <el-option
              v-for="m in modelOptions"
              :key="m.id"
              :label="m.name"
              :value="m.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="向量化模型">
          <el-select
            v-model="formData.embeddingModel"
            class="w-full!"
            filterable
            allow-create
            clearable
            default-first-option
            placeholder="可选，可手动输入"
          >
            <el-option
              v-for="m in modelOptions"
              :key="m.id"
              :label="m.name"
              :value="m.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="设为默认">
          <el-switch v-model="formData.isDefault" />
        </el-form-item>
        <el-form-item label="启用">
          <el-switch v-model="formData.enabled" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave"
          >保存</el-button
        >
      </template>
    </el-dialog>
  </LrPage>
</template>
