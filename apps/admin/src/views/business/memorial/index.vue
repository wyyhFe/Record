<script setup lang="ts">
import { reactive, ref } from "vue";
import { Plus } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDate, daysUntil } from "@/utils/format";
import LrPage from "@/components/lr/LrPage.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import LrAccountSelect from "@/components/lr/LrAccountSelect.vue";
import {
  getAdminMemorials,
  createAdminMemorial,
  updateAdminMemorial,
  deleteAdminMemorial
} from "@/api/admin";
import type { MemorialVO } from "@/api/memorial";
import { useAdminList } from "@/composables/useAdminList";

defineOptions({ name: "MemorialManage" });

const { accountId, rows, total, current, size, loading, load, pageChange } =
  useAdminList<MemorialVO>(getAdminMemorials);

const TYPE_LABELS: Record<string, string> = {
  BIRTHDAY: "生日",
  ANNIVERSARY: "纪念日",
  HOLIDAY: "节日",
  OTHER: "其他"
};

const dialogVisible = ref(false);
const saving = ref(false);
const isEdit = ref(false);
const form = reactive({
  id: "" as string | number,
  title: "",
  type: "ANNIVERSARY",
  memorialDate: "",
  annualRepeat: true,
  remark: ""
});

function openCreate() {
  isEdit.value = false;
  form.id = "";
  form.title = "";
  form.type = "ANNIVERSARY";
  form.memorialDate = "";
  form.annualRepeat = true;
  form.remark = "";
  dialogVisible.value = true;
}

function openEdit(row: any) {
  isEdit.value = true;
  form.id = row.id;
  form.title = row.title;
  form.type = row.type || "ANNIVERSARY";
  form.memorialDate = row.memorialDate;
  form.annualRepeat = row.annualRepeat !== false;
  form.remark = row.remark ?? "";
  dialogVisible.value = true;
}

async function save() {
  if (!form.title.trim() || !form.memorialDate) {
    message("请填写标题与纪念日期", { type: "warning" });
    return;
  }
  saving.value = true;
  const payload = {
    title: form.title.trim(),
    type: form.type,
    memorialDate: form.memorialDate,
    annualRepeat: form.annualRepeat,
    remark: form.remark || undefined
  };
  try {
    const res = isEdit.value
      ? await updateAdminMemorial(accountId.value, form.id, payload)
      : await createAdminMemorial(accountId.value, payload);
    if (res.code === 0) {
      message(isEdit.value ? "纪念日已更新" : "纪念日已创建", {
        type: "success"
      });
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

async function remove(row: any) {
  const ok = await confirmAction(
    `删除纪念日《${row.title}》？`,
    "删除纪念日",
    "删除"
  );
  if (!ok) return;
  const { code, message: msg } = await deleteAdminMemorial(
    accountId.value,
    row.id
  );
  if (code === 0) {
    message("纪念日已删除", { type: "success" });
    load();
  } else {
    message(userFacingError(msg, "删除失败，请稍后重试"), { type: "error" });
  }
}

function countdown(row: any) {
  const days = daysUntil(row.memorialDate);
  if (days === null) return "—";
  if (days === 0) return "就是今天";
  if (days > 0) return `${days} 天后`;
  return `${Math.abs(days)} 天前`;
}
</script>

<template>
  <LrPage
    title="纪念日管理"
    description="生日、纪念日与节日；每年重复的日期会按下一次到来计算。"
    accent="var(--lr-memorial)"
  >
    <section class="lr-surface">
      <div class="lr-toolbar">
        <LrAccountSelect v-model="accountId" />
        <span class="lr-toolbar-spacer" />
        <span class="lr-muted lr-num" style="font-size: 12px"
          >共 {{ total }} 个</span
        >
        <el-button
          v-perms="'memorial:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          新建纪念日
        </el-button>
      </div>

      <div class="lr-table-wrap">
        <el-table v-loading="loading" :data="rows">
          <template #empty>
            <LrEmpty
              title="还没有纪念日"
              description="把重要的日子记下来，提醒才会按时触达。"
            />
          </template>
          <el-table-column label="标题" min-width="200">
            <template #default="{ row }">
              <span class="lr-strong">{{ row.title }}</span>
              <span
                v-if="row.remark"
                class="lr-muted"
                style="display: block; margin-top: 2px; font-size: 11.5px"
              >
                {{ row.remark }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="类型" width="100">
            <template #default="{ row }">
              <span class="lr-chip">{{
                TYPE_LABELS[row.type] || row.type || "其他"
              }}</span>
            </template>
          </el-table-column>
          <el-table-column label="纪念日期" width="120">
            <template #default="{ row }">
              <span class="lr-num">{{ formatDate(row.memorialDate) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="倒计时" width="110">
            <template #default="{ row }">
              <span
                class="lr-num"
                :style="{
                  color:
                    countdown(row) === '就是今天'
                      ? 'var(--lr-primary)'
                      : 'var(--lr-ink-2)',
                  fontWeight: countdown(row) === '就是今天' ? 600 : 400
                }"
              >
                {{ countdown(row) }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="每年重复" width="96">
            <template #default="{ row }">
              <span class="lr-muted">{{ row.annualRepeat ? "是" : "否" }}</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button
                v-perms="'memorial:update'"
                link
                type="primary"
                @click="openEdit(row)"
              >
                编辑
              </el-button>
              <el-button
                v-perms="'memorial:delete'"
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

      <div style="display: flex; justify-content: flex-end; padding: 0 14px">
        <el-pagination
          :current-page="current"
          :page-size="size"
          :total="total"
          layout="total, prev, pager, next"
          background
          @current-change="pageChange"
        />
      </div>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑纪念日' : '新建纪念日'"
      width="460px"
    >
      <el-form label-position="top">
        <el-form-item label="标题" required>
          <el-input
            v-model="form.title"
            maxlength="60"
            placeholder="例如：我们的相识日"
          />
        </el-form-item>
        <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px">
          <el-form-item label="类型">
            <el-select v-model="form.type" style="width: 100%">
              <el-option label="生日" value="BIRTHDAY" />
              <el-option label="纪念日" value="ANNIVERSARY" />
              <el-option label="节日" value="HOLIDAY" />
              <el-option label="其他" value="OTHER" />
            </el-select>
          </el-form-item>
          <el-form-item label="日期" required>
            <el-date-picker
              v-model="form.memorialDate"
              type="date"
              value-format="YYYY-MM-DD"
              style="width: 100%"
            />
          </el-form-item>
        </div>
        <el-form-item label="每年重复">
          <el-switch v-model="form.annualRepeat" />
        </el-form-item>
        <el-form-item label="备注">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            maxlength="200"
            placeholder="想记住的细节"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">
          {{ isEdit ? "保存修改" : "创建纪念日" }}
        </el-button>
      </template>
    </el-dialog>
  </LrPage>
</template>
