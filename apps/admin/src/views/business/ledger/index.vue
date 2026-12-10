<script setup lang="ts">
import { computed, reactive, ref, watch } from "vue";
import { Plus, Refresh, Search } from "@element-plus/icons-vue";
import dayjs from "dayjs";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDate, formatMoney } from "@/utils/format";
import { resolveImage } from "@/utils/image";
import LrPage from "@/components/lr/LrPage.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import LrAccountSelect from "@/components/lr/LrAccountSelect.vue";
import {
  getAdminLedgerEntries,
  getAdminLedgerBooks,
  createAdminLedgerEntry,
  updateAdminLedgerEntry,
  deleteAdminLedgerEntry,
  getAdminTags,
  type TagVO
} from "@/api/admin";
import type { LedgerBookVO, LedgerEntryVO } from "@/api/ledger";
import { useAdminList } from "@/composables/useAdminList";

defineOptions({ name: "LedgerManage" });

const now = dayjs();
const year = ref(now.year());
const years = Array.from({ length: 5 }, (_, index) => now.year() - index);

const list = useAdminList<LedgerEntryVO>(
  (params: any) =>
    getAdminLedgerEntries({
      ...params,
      month: params.month || undefined,
      bookId: params.bookId || undefined
    } as any),
  {
    year: now.year(),
    month: now.month() + 1,
    bookId: ""
  }
);

const {
  accountId,
  rows,
  total,
  current,
  size,
  loading,
  error,
  filters,
  load,
  search,
  reset,
  pageChange,
  sizeChange
} = list;

const books = ref<LedgerBookVO[]>([]);
const tags = ref<TagVO[]>([]);

const tagMap = computed(() => {
  const map = new Map<string, TagVO>();
  tags.value.forEach(tag => map.set(String(tag.id), tag));
  return map;
});

const bookMap = computed(() => {
  const map = new Map<string, LedgerBookVO>();
  books.value.forEach(book => map.set(String(book.id), book));
  return map;
});

const pageIncome = computed(() =>
  rows.value
    .filter(row => Number(row.type) === 1)
    .reduce((sum, row) => sum + Number(row.amount || 0), 0)
);
const pageExpense = computed(() =>
  rows.value
    .filter(row => Number(row.type) === 2)
    .reduce((sum, row) => sum + Number(row.amount || 0), 0)
);

async function loadContext() {
  if (!accountId.value) return;
  try {
    const [bookRes, tagRes] = await Promise.all([
      getAdminLedgerBooks({
        accountId: accountId.value,
        current: 1,
        size: 100
      }),
      getAdminTags({ accountId: accountId.value, moduleType: 2 })
    ]);
    if (bookRes.code === 0) books.value = bookRes.data?.list ?? [];
    if (tagRes.code === 0) tags.value = tagRes.data ?? [];
  } catch {
    books.value = [];
  }
}

watch(accountId, loadContext, { immediate: true });

const dialogVisible = ref(false);
const saving = ref(false);
const isEdit = ref(false);
const form = reactive({
  id: "" as string | number,
  bookId: "" as string | number,
  type: 2 as 1 | 2,
  amount: 0,
  entryDate: now.format("YYYY-MM-DD"),
  remark: "",
  tagIds: [] as Array<string | number>
});

function openCreate() {
  if (!books.value.length) {
    message("该账号还没有账本，请先到「账本管理」创建账本", {
      type: "warning"
    });
    return;
  }
  isEdit.value = false;
  form.id = "";
  form.bookId = books.value[0].id;
  form.type = 2;
  form.amount = 0;
  form.entryDate = dayjs().format("YYYY-MM-DD");
  form.remark = "";
  form.tagIds = [];
  dialogVisible.value = true;
}

function openEdit(row: any) {
  isEdit.value = true;
  form.id = row.id;
  form.bookId = row.bookId ?? books.value[0]?.id ?? "";
  form.type = row.type;
  form.amount = Number(row.amount);
  form.entryDate = row.entryDate;
  form.remark = row.remark ?? "";
  form.tagIds = (row.tagIds ?? []).map(id => id);
  dialogVisible.value = true;
}

async function save() {
  if (!form.bookId) {
    message("请选择账本", { type: "warning" });
    return;
  }
  if (!form.amount || Number(form.amount) <= 0) {
    message("金额需要大于 0", { type: "warning" });
    return;
  }
  saving.value = true;
  const payload = {
    bookId: form.bookId,
    type: form.type,
    amount: Number(form.amount),
    entryDate: form.entryDate,
    remark: form.remark || undefined,
    tagIds: form.tagIds
  };
  try {
    const res = isEdit.value
      ? await updateAdminLedgerEntry(accountId.value, form.id, payload)
      : await createAdminLedgerEntry(accountId.value, payload);
    if (res.code === 0) {
      message(isEdit.value ? "流水已更新" : "流水已创建", { type: "success" });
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
    `删除这笔 ${Number(row.type) === 1 ? "收入" : "支出"} ¥${formatMoney(row.amount)} 的流水？`,
    "删除流水",
    "删除"
  );
  if (!ok) return;
  const { code, message: msg } = await deleteAdminLedgerEntry(
    accountId.value,
    row.id
  );
  if (code === 0) {
    message("流水已删除", { type: "success" });
    load();
  } else {
    message(userFacingError(msg, "删除失败，请稍后重试"), { type: "error" });
  }
}

function tagsOf(row: any) {
  return (row.tagIds ?? [])
    .map(id => tagMap.value.get(String(id)))
    .filter(Boolean) as TagVO[];
}
</script>

<template>
  <LrPage
    title="记账管理"
    description="按账号、月份查看流水；金额保留两位小数，收入与支出用颜色区分。"
    accent="var(--lr-ledger)"
  >
    <section class="lr-surface">
      <div class="lr-toolbar">
        <LrAccountSelect v-model="accountId" />
        <el-select v-model="filters.year" style="width: 110px">
          <el-option
            v-for="item in years"
            :key="item"
            :label="`${item} 年`"
            :value="item"
          />
        </el-select>
        <el-select v-model="filters.month" style="width: 110px">
          <el-option label="全年" value="" />
          <el-option v-for="m in 12" :key="m" :label="`${m} 月`" :value="m" />
        </el-select>
        <el-select
          v-model="filters.bookId"
          placeholder="全部账本"
          clearable
          style="width: 150px"
        >
          <el-option
            v-for="book in books"
            :key="book.id"
            :label="book.name"
            :value="book.id"
          />
        </el-select>
        <el-button type="primary" :icon="Search" @click="search"
          >查询</el-button
        >
        <el-button :icon="Refresh" @click="reset">重置</el-button>
        <span class="lr-toolbar-spacer" />
        <el-button
          v-perms="'ledger:entry:create'"
          type="primary"
          :icon="Plus"
          @click="openCreate"
        >
          记一笔
        </el-button>
      </div>

      <div class="ledger-sum">
        <div class="ledger-sum-item">
          <span class="lr-muted">本页收入</span>
          <b class="lr-num" style="color: var(--lr-success)">
            ¥{{ formatMoney(pageIncome) }}
          </b>
        </div>
        <div class="ledger-sum-item">
          <span class="lr-muted">本页支出</span>
          <b class="lr-num" style="color: var(--lr-danger)">
            ¥{{ formatMoney(pageExpense) }}
          </b>
        </div>
        <div class="ledger-sum-item">
          <span class="lr-muted">合计</span>
          <b class="lr-num">{{ total }} 条</b>
        </div>
      </div>

      <div class="lr-table-wrap">
        <el-table v-loading="loading" :data="rows">
          <template #empty>
            <LrEmpty
              title="这个月份还没有流水"
              description="换个月份，或点击「记一笔」为账号补录一条。"
            />
          </template>
          <el-table-column label="日期" width="116">
            <template #default="{ row }">
              <span class="lr-num">{{ formatDate(row.entryDate) }}</span>
            </template>
          </el-table-column>
          <el-table-column label="类型" width="84">
            <template #default="{ row }">
              <span
                class="lr-chip"
                :style="{
                  '--chip-color':
                    Number(row.type) === 1 ? '#0e9f6e' : '#e5484d',
                  '--chip-bg':
                    Number(row.type) === 1
                      ? 'rgb(14 159 110 / 10%)'
                      : 'rgb(229 72 77 / 10%)'
                }"
              >
                {{ Number(row.type) === 1 ? "收入" : "支出" }}
              </span>
            </template>
          </el-table-column>
          <el-table-column label="金额" width="130" align="right">
            <template #default="{ row }">
              <b
                class="lr-num"
                :style="{
                  color:
                    Number(row.type) === 1
                      ? 'var(--lr-success)'
                      : 'var(--lr-danger)'
                }"
              >
                {{ Number(row.type) === 1 ? "+" : "-"
                }}{{ formatMoney(row.amount) }}
              </b>
            </template>
          </el-table-column>
          <el-table-column label="账本" width="130">
            <template #default="{ row }">
              <span class="lr-muted">{{
                bookMap.get(String(row.bookId))?.name || "—"
              }}</span>
            </template>
          </el-table-column>
          <el-table-column label="标签" min-width="150">
            <template #default="{ row }">
              <div
                v-if="tagsOf(row).length"
                style="display: flex; flex-wrap: wrap; gap: 4px"
              >
                <span
                  v-for="tag in tagsOf(row)"
                  :key="tag.id"
                  class="lr-chip"
                  :style="{
                    '--chip-color': tag.color || 'var(--lr-ink-2)',
                    '--chip-bg': `${tag.color || '#64748b'}14`
                  }"
                >
                  {{ tag.name }}
                </span>
              </div>
              <span v-else class="lr-muted">—</span>
            </template>
          </el-table-column>
          <el-table-column label="备注" min-width="180" show-overflow-tooltip>
            <template #default="{ row }">
              <span class="lr-muted">{{ row.remark || "—" }}</span>
            </template>
          </el-table-column>
          <el-table-column label="凭证" width="74">
            <template #default="{ row }">
              <el-image
                v-if="row.imagePath"
                :src="resolveImage(row.imagePath)"
                :preview-src-list="[resolveImage(row.imagePath)]"
                preview-teleported
                fit="cover"
                style="width: 34px; height: 34px; border-radius: 7px"
              />
              <span v-else class="lr-muted">—</span>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="120" fixed="right">
            <template #default="{ row }">
              <el-button
                v-perms="'ledger:entry:update'"
                link
                type="primary"
                @click="openEdit(row)"
              >
                编辑
              </el-button>
              <el-button
                v-perms="'ledger:entry:delete'"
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
          :page-sizes="[10, 20, 50]"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="pageChange"
          @size-change="sizeChange"
        />
      </div>
      <p
        v-if="error"
        style="padding: 0 16px 14px; font-size: 12px; color: var(--lr-danger)"
      >
        {{ error }}
      </p>
    </section>

    <el-dialog
      v-model="dialogVisible"
      :title="isEdit ? '编辑流水' : '记一笔'"
      width="480px"
    >
      <el-form label-position="top">
        <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px">
          <el-form-item label="类型">
            <el-radio-group v-model="form.type">
              <el-radio-button :value="2">支出</el-radio-button>
              <el-radio-button :value="1">收入</el-radio-button>
            </el-radio-group>
          </el-form-item>
          <el-form-item label="日期">
            <el-date-picker
              v-model="form.entryDate"
              type="date"
              value-format="YYYY-MM-DD"
              style="width: 100%"
            />
          </el-form-item>
        </div>
        <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 12px">
          <el-form-item label="金额" required>
            <el-input-number
              v-model="form.amount"
              :min="0.01"
              :precision="2"
              :step="10"
              controls-position="right"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="账本" required>
            <el-select v-model="form.bookId" style="width: 100%">
              <el-option
                v-for="book in books"
                :key="book.id"
                :label="book.name"
                :value="book.id"
              />
            </el-select>
          </el-form-item>
        </div>
        <el-form-item label="标签">
          <el-select
            v-model="form.tagIds"
            multiple
            collapse-tags
            placeholder="选择标签"
            style="width: 100%"
          >
            <el-option
              v-for="tag in tags.filter(item => item.ledgerType === form.type)"
              :key="tag.id"
              :label="tag.name"
              :value="tag.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input
            v-model="form.remark"
            type="textarea"
            :rows="2"
            maxlength="200"
            placeholder="这笔钱花在哪里"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="save">
          {{ isEdit ? "保存修改" : "保存流水" }}
        </el-button>
      </template>
    </el-dialog>
  </LrPage>
</template>

<style scoped lang="scss">
.ledger-sum {
  display: flex;
  gap: 32px;
  padding: 14px 18px;
  border-bottom: 1px solid var(--lr-line);
  background: var(--lr-surface-2);
}

.ledger-sum-item {
  display: flex;
  gap: 8px;
  align-items: baseline;
  font-size: 12.5px;
}

.ledger-sum-item b {
  font-size: 15px;
}
</style>
