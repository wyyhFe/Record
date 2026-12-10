<script setup lang="ts">
import { computed, reactive, ref, watch } from "vue";
import { Plus } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import LrPage from "@/components/lr/LrPage.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import LrAccountSelect from "@/components/lr/LrAccountSelect.vue";
import {
  getAdminTags,
  getAdminTagTemplates,
  createAdminTag,
  createAdminTagFromTemplate,
  updateAdminTag,
  deleteAdminTag,
  type TagVO
} from "@/api/admin";
import { useUserStoreHook } from "@/store/modules/user";

defineOptions({ name: "TagLibrary" });

const userStore = useUserStoreHook();
const accountId = ref<string>(
  userStore.accountId ? String(userStore.accountId) : ""
);
const tab = ref<"user" | "template">("user");
const moduleFilter = ref<number | "">("");
const userTags = ref<TagVO[]>([]);
const templates = ref<TagVO[]>([]);
const loading = ref(false);

const MODULE_LABELS: Record<number, string> = { 1: "日记", 2: "记账" };
const LEDGER_LABELS: Record<number, string> = { 1: "支出", 2: "收入" };

const visibleTemplates = computed(() =>
  templates.value.filter(
    item => !moduleFilter.value || item.moduleType === moduleFilter.value
  )
);

async function load() {
  if (!accountId.value) return;
  loading.value = true;
  try {
    const [userRes, templateRes] = await Promise.all([
      getAdminTags({
        accountId: accountId.value,
        moduleType: moduleFilter.value || undefined
      }),
      getAdminTagTemplates({
        moduleType: moduleFilter.value || undefined
      })
    ]);
    if (userRes.code === 0) userTags.value = userRes.data ?? [];
    if (templateRes.code === 0) templates.value = templateRes.data ?? [];
  } finally {
    loading.value = false;
  }
}

watch([accountId, moduleFilter], load, { immediate: true });

const dialogVisible = ref(false);
const saving = ref(false);
const isEdit = ref(false);
const form = reactive({
  id: "" as string | number,
  name: "",
  color: "#4f46e5",
  moduleType: 1 as number,
  ledgerType: 1 as number
});

function openCreate() {
  isEdit.value = false;
  form.id = "";
  form.name = "";
  form.color = "#4f46e5";
  form.moduleType = 1;
  form.ledgerType = 1;
  dialogVisible.value = true;
}

function openEdit(tag: any) {
  isEdit.value = true;
  form.id = tag.id;
  form.name = tag.name;
  form.color = tag.color || "#4f46e5";
  form.moduleType = tag.moduleType ?? 1;
  form.ledgerType = tag.ledgerType ?? 1;
  dialogVisible.value = true;
}

async function save() {
  if (!form.name.trim()) {
    message("请填写标签名称", { type: "warning" });
    return;
  }
  saving.value = true;
  try {
    const res = isEdit.value
      ? await updateAdminTag(accountId.value, form.id, {
          name: form.name.trim(),
          color: form.color,
          ledgerType: form.moduleType === 2 ? form.ledgerType : undefined
        })
      : await createAdminTag(accountId.value, {
          name: form.name.trim(),
          color: form.color,
          moduleType: form.moduleType,
          ledgerType: form.moduleType === 2 ? form.ledgerType : undefined
        });
    if (res.code === 0) {
      message(isEdit.value ? "标签已更新" : "标签已创建", { type: "success" });
      dialogVisible.value = false;
      load();
    } else {
      message(userFacingError(res.message, "保存失败，请检查填写内容后重试"), {
        type: "error"
      });
    }
  } finally {
    saving.value = false;
  }
}

async function useTemplate(tag: any) {
  const { code, message: msg } = await createAdminTagFromTemplate(
    accountId.value,
    {
      templateId: tag.id
    }
  );
  if (code === 0) {
    message(`已为账号添加「${tag.name}」`, { type: "success" });
    load();
  } else {
    message(userFacingError(msg, "添加失败，请稍后重试"), { type: "error" });
  }
}

async function remove(tag: any) {
  const ok = await confirmAction(
    `删除标签「${tag.name}」后，已关联的内容会失去这个标签。`,
    "删除标签",
    "删除"
  );
  if (!ok) return;
  const { code, message: msg } = await deleteAdminTag(accountId.value, tag.id);
  if (code === 0) {
    message("标签已删除", { type: "success" });
    load();
  } else {
    message(userFacingError(msg, "删除失败，请稍后重试"), { type: "error" });
  }
}

function moduleText(tag: any) {
  const module = MODULE_LABELS[tag.moduleType ?? 1] ?? "—";
  if (tag.moduleType === 2) {
    return `${module} · ${LEDGER_LABELS[tag.ledgerType ?? 1] ?? "支出"}`;
  }
  return module;
}
</script>

<template>
  <LrPage
    title="标签库"
    description="标签用于日记与记账的归类；系统模板可直接复制给账号使用。"
    accent="var(--lr-ops)"
  >
    <section class="lr-surface">
      <div class="lr-toolbar">
        <LrAccountSelect v-model="accountId" />
        <el-radio-group v-model="tab">
          <el-radio-button value="user">账号标签</el-radio-button>
          <el-radio-button value="template">系统模板</el-radio-button>
        </el-radio-group>
        <el-select
          v-model="moduleFilter"
          placeholder="全部模块"
          clearable
          style="width: 130px"
        >
          <el-option label="日记" :value="1" />
          <el-option label="记账" :value="2" />
        </el-select>
        <span class="lr-toolbar-spacer" />
        <el-button
          v-if="tab === 'user'"
          v-perms="'tag:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新建标签
        </el-button>
      </div>

      <div v-if="tab === 'user'" class="lr-table-wrap">
        <el-table v-loading="loading" :data="userTags">
          <template #empty>
            <LrEmpty
              title="这个账号还没有自定义标签"
              description="从系统模板里挑一个，或新建一个贴合账号内容的标签。"
            />
          </template>
          <el-table-column label="标签" min-width="200">
            <template #default="{ row }">
              <span class="lr-row lr-gap-10">
                <span
                  class="tag-dot"
                  :style="{ background: row.color || '#64748b' }"
                />
                <span class="lr-strong">{{ row.name }}</span>
              </span>
            </template>
          </el-table-column>
          <el-table-column label="适用" width="140">
            <template #default="{ row }">
              <span class="lr-muted">{{ moduleText(row) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="颜色" width="120">
            <template #default="{ row }">
              <span class="lr-muted lr-num" style="font-size: 12px">
                {{ row.color || "—" }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button
                v-perms="'tag:update'"
                link
                type="primary"
                @click="openEdit(row)"
              >
                编辑
              </el-button>
              <el-button
                v-perms="'tag:delete'"
                link
                type="danger"
                @click="remove(row)"
              >
                删除
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>

      <div v-else class="lr-table-wrap">
        <el-table v-loading="loading" :data="visibleTemplates">
          <template #empty>
            <LrEmpty
              title="没有匹配的模板"
              description="换一个模块筛选试试。"
            />
          </template>
          <el-table-column label="模板" min-width="200">
            <template #default="{ row }">
              <span class="lr-row lr-gap-10">
                <span
                  class="tag-dot"
                  :style="{ background: row.color || '#64748b' }"
                />
                <span class="lr-strong">{{ row.name }}</span>
              </span>
            </template>
          </el-table-column>
          <el-table-column label="适用" width="140">
            <template #default="{ row }">
              <span class="lr-muted">{{ moduleText(row) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="130" fixed="right">
            <template #default="{ row }">
              <el-button
                v-perms="'tag:create'"
                link
                type="primary"
                @click="useTemplate(row)"
              >
                添加到账号
              </el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑标签' : '新建标签'"
      width="420px"
    >
      <el-form label-position="top">
        <el-form-item label="名称" required>
          <el-input
            v-model="form.name"
            maxlength="20"
            placeholder="例如：旅行"
          />
        </el-form-item>
        <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px">
          <el-form-item label="模块">
            <el-select
              v-model="form.moduleType"
              :disabled="isEdit"
              style="width: 100%"
            >
              <el-option label="日记" :value="1" />
              <el-option label="记账" :value="2" />
            </el-select>
          </el-form-item>
          <el-form-item v-if="form.moduleType === 2" label="收支">
            <el-select v-model="form.ledgerType" style="width: 100%">
              <el-option label="支出" :value="1" />
              <el-option label="收入" :value="2" />
            </el-select>
          </el-form-item>
        </div>
        <el-form-item label="颜色">
          <el-color-picker v-model="form.color" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">
          {{ isEdit ? "保存修改" : "创建标签" }}
        </el-button>
      </template>
    </el-dialog>
  </LrPage>
</template>

<style scoped lang="scss">
.tag-dot {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 3px;
}
</style>
