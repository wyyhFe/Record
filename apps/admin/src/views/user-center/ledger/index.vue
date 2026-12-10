<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from "vue";
import { Plus } from "@element-plus/icons-vue";
import dayjs from "dayjs";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDate, formatMoney, formatMonthDay } from "@/utils/format";
import { resolveImage } from "@/utils/image";
import LrIcon from "@/components/lr/LrIcon.vue";
import {
  getLedgerEntryList,
  getLedgerBookList,
  createLedgerBook,
  createLedgerEntry,
  updateLedgerEntry,
  deleteLedgerEntry,
  type LedgerEntryVO,
  type LedgerBookVO
} from "@/api/ledger";
import { getTagList, type TagVO } from "@/api/tags";

defineOptions({ name: "MeLedger" });

const month = ref(dayjs().format("YYYY-MM"));
const loading = ref(false);
const entries = ref<LedgerEntryVO[]>([]);
const books = ref<LedgerBookVO[]>([]);
const tags = ref<TagVO[]>([]);
const bookFilter = ref<string | number>("");

const tagMap = computed(() => {
  const map = new Map<string, TagVO>();
  tags.value.forEach(tag => map.set(String(tag.id), tag));
  return map;
});

const income = computed(() =>
  entries.value
    .filter(item => Number(item.type) === 1)
    .reduce((sum, item) => sum + Number(item.amount || 0), 0)
);
const expense = computed(() =>
  entries.value
    .filter(item => Number(item.type) === 2)
    .reduce((sum, item) => sum + Number(item.amount || 0), 0)
);

const filteredEntries = computed(() =>
  entries.value.filter(
    item =>
      !bookFilter.value || String(item.bookId) === String(bookFilter.value)
  )
);

const grouped = computed(() => {
  const map = new Map<string, LedgerEntryVO[]>();
  filteredEntries.value.forEach(item => {
    const key = item.entryDate;
    const list = map.get(key) ?? [];
    list.push(item);
    map.set(key, list);
  });
  return Array.from(map.entries())
    .sort((a, b) => (a[0] < b[0] ? 1 : -1))
    .map(([date, list]) => ({
      date,
      list: list.sort((a, b) => Number(b.id) - Number(a.id)),
      dayExpense: list
        .filter(item => Number(item.type) === 2)
        .reduce((sum, item) => sum + Number(item.amount || 0), 0)
    }));
});

const currentYear = computed(() => Number(month.value.slice(0, 4)));
const currentMonth = computed(() => Number(month.value.slice(5, 7)));

async function loadEntries() {
  loading.value = true;
  try {
    const { code, data } = await getLedgerEntryList({
      current: 1,
      size: 100,
      year: currentYear.value,
      month: currentMonth.value
    });
    if (code === 0) entries.value = data.list ?? [];
  } finally {
    loading.value = false;
  }
}

async function loadContext() {
  const [bookRes, tagRes] = await Promise.all([
    getLedgerBookList({ current: 1, size: 100 }),
    getTagList({ moduleType: 2 })
  ]);
  if (bookRes.code === 0) books.value = bookRes.data?.list ?? [];
  if (tagRes.code === 0) tags.value = tagRes.data ?? [];
}

watch(month, loadEntries);

// ==================== 账本 ====================

const bookDialog = ref(false);
const bookSaving = ref(false);
const bookForm = reactive({ name: "", description: "" });

function openBookCreate() {
  bookForm.name = "";
  bookForm.description = "";
  bookDialog.value = true;
}

async function saveBook() {
  if (!bookForm.name.trim()) {
    message("请填写账本名称", { type: "warning" });
    return;
  }
  bookSaving.value = true;
  try {
    const { code } = await createLedgerBook({
      name: bookForm.name.trim(),
      description: bookForm.description || undefined
    });
    if (code === 0) {
      message("账本已创建", { type: "success" });
      bookDialog.value = false;
      await loadContext();
    }
  } finally {
    bookSaving.value = false;
  }
}

// ==================== 流水 ====================

const editorVisible = ref(false);
const saving = ref(false);
const isEdit = ref(false);
const form = reactive({
  id: "" as string | number,
  bookId: "" as string | number,
  type: 2 as 1 | 2,
  amount: 0,
  entryDate: dayjs().format("YYYY-MM-DD"),
  remark: "",
  tagIds: [] as Array<number | string>
});

function openCreate() {
  if (!books.value.length) {
    message("先建一个账本，再记第一笔", { type: "warning" });
    openBookCreate();
    return;
  }
  isEdit.value = false;
  form.id = "";
  form.bookId = bookFilter.value || books.value[0]?.id || "";
  form.type = 2;
  form.amount = 0;
  form.entryDate = dayjs().format("YYYY-MM-DD");
  form.remark = "";
  form.tagIds = [];
  editorVisible.value = true;
}

function openEdit(row: LedgerEntryVO) {
  isEdit.value = true;
  form.id = row.id;
  form.bookId = row.bookId ?? books.value[0]?.id ?? "";
  form.type = Number(row.type) === 1 ? 1 : 2;
  form.amount = Number(row.amount);
  form.entryDate = row.entryDate;
  form.remark = row.remark ?? "";
  form.tagIds = (row.tagIds ?? []).map(id => id);
  editorVisible.value = true;
}

async function saveEntry() {
  if (!form.bookId) {
    message("请选择账本", { type: "warning" });
    return;
  }
  if (!form.amount || Number(form.amount) <= 0) {
    message("金额要大于 0", { type: "warning" });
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
      ? await updateLedgerEntry(form.id, payload)
      : await createLedgerEntry(payload);
    if (res.code === 0) {
      message(isEdit.value ? "这笔已更新" : "已记一笔", { type: "success" });
      editorVisible.value = false;
      loadEntries();
    } else {
      message(userFacingError(res.message, "保存失败，请检查填写内容后重试"), {
        type: "error"
      });
    }
  } finally {
    saving.value = false;
  }
}

async function removeEntry(row: LedgerEntryVO) {
  const ok = await confirmAction(
    `删除这笔 ${Number(row.type) === 1 ? "收入" : "支出"} ¥${formatMoney(row.amount)}？`,
    "删除流水",
    "删除"
  );
  if (!ok) return;
  const { code } = await deleteLedgerEntry(row.id);
  if (code === 0) {
    message("已删除", { type: "success" });
    loadEntries();
  }
}

function tagsOf(row: LedgerEntryVO) {
  return (row.tagIds ?? [])
    .map(id => tagMap.value.get(String(id)))
    .filter(Boolean) as TagVO[];
}

function bookNameOf(row: LedgerEntryVO) {
  return books.value.find(book => String(book.id) === String(row.bookId))?.name;
}

onMounted(async () => {
  await Promise.all([loadEntries(), loadContext()]);
});
</script>

<template>
  <div class="uc-page">
    <div class="uc-page-head">
      <div>
        <h1 class="uc-title">记账</h1>
        <p class="uc-subtitle">看清楚钱去了哪里，也记得留一点给未来。</p>
      </div>
      <div class="lr-row lr-gap-10" style="flex-wrap: wrap">
        <el-date-picker
          v-model="month"
          type="month"
          value-format="YYYY-MM"
          placeholder="选择月份"
          style="width: 140px"
        />
        <el-button round @click="openBookCreate">新建账本</el-button>
        <el-button type="primary" round :icon="Plus" @click="openCreate">
          记一笔
        </el-button>
      </div>
    </div>

    <section class="uc-hero" style="padding: 24px 28px">
      <div
        class="lr-row"
        style="gap: 44px; flex-wrap: wrap; position: relative; z-index: 1"
      >
        <div>
          <div class="uc-hero-metric-label">本月支出</div>
          <div class="uc-hero-metric-value lr-num">
            ¥{{ formatMoney(expense) }}
          </div>
        </div>
        <div>
          <div class="uc-hero-metric-label">本月收入</div>
          <div class="uc-hero-metric-value lr-num">
            ¥{{ formatMoney(income) }}
          </div>
        </div>
        <div>
          <div class="uc-hero-metric-label">结余</div>
          <div class="uc-hero-metric-value lr-num">
            ¥{{ formatMoney(income - expense) }}
          </div>
        </div>
      </div>
    </section>

    <div class="lr-row lr-gap-10" style="margin: 18px 0 12px; flex-wrap: wrap">
      <el-select
        v-model="bookFilter"
        placeholder="全部账本"
        clearable
        style="width: 170px"
      >
        <el-option
          v-for="book in books"
          :key="book.id"
          :label="book.name"
          :value="book.id"
        />
      </el-select>
      <span class="lr-muted" style="font-size: 12.5px">
        共 {{ filteredEntries.length }} 笔
      </span>
    </div>

    <div v-loading="loading">
      <div v-if="grouped.length === 0" class="uc-card uc-empty">
        <div class="uc-empty-title">这个月还没有记账</div>
        <p class="uc-empty-desc">从今天的第一笔开始吧。</p>
        <el-button type="primary" round @click="openCreate">记一笔</el-button>
      </div>

      <div v-else style="display: flex; flex-direction: column; gap: 14px">
        <section v-for="group in grouped" :key="group.date" class="uc-card">
          <div class="uc-card-pad" style="padding-bottom: 8px">
            <div class="ledger-day-head">
              <span class="ledger-day lr-num">
                {{ formatMonthDay(group.date) }}
                <span class="lr-muted" style="font-size: 11px">
                  周{{
                    ["日", "一", "二", "三", "四", "五", "六"][
                      dayjs(group.date).day()
                    ]
                  }}
                </span>
              </span>
              <span class="lr-muted lr-num" style="font-size: 12px">
                支出 ¥{{ formatMoney(group.dayExpense) }}
              </span>
            </div>

            <div v-for="row in group.list" :key="row.id" class="ledger-entry">
              <div
                class="uc-icon-tile"
                :style="{
                  '--tile-color':
                    Number(row.type) === 1 ? '#0e9f6e' : '#e5484d',
                  '--tile-bg':
                    Number(row.type) === 1
                      ? 'rgb(14 159 110 / 10%)'
                      : 'rgb(229 72 77 / 10%)'
                }"
              >
                <LrIcon
                  :name="Number(row.type) === 1 ? 'ep:money' : 'ep:wallet'"
                  :size="17"
                />
              </div>
              <div style="flex: 1; min-width: 0">
                <div class="uc-list-title">
                  {{ row.remark || (Number(row.type) === 1 ? "收入" : "支出") }}
                </div>
                <div class="uc-list-meta">
                  {{ bookNameOf(row) || "—" }}
                  <template v-if="tagsOf(row).length">
                    ·
                    {{
                      tagsOf(row)
                        .map(tag => tag.name)
                        .join("、")
                    }}
                  </template>
                </div>
              </div>
              <div style="display: flex; align-items: center; gap: 10px">
                <el-image
                  v-if="row.imagePath"
                  :src="resolveImage(row.imagePath)"
                  :preview-src-list="[resolveImage(row.imagePath)]"
                  preview-teleported
                  fit="cover"
                  style="width: 32px; height: 32px; border-radius: 8px"
                />
                <span
                  class="ledger-amount lr-num"
                  :style="{
                    color:
                      Number(row.type) === 1
                        ? 'var(--lr-success)'
                        : 'var(--lr-danger)'
                  }"
                >
                  {{ Number(row.type) === 1 ? "+" : "-"
                  }}{{ formatMoney(row.amount) }}
                </span>
                <el-button link @click="openEdit(row)">编辑</el-button>
                <el-button link type="danger" @click="removeEntry(row)"
                  >删除</el-button
                >
              </div>
            </div>
          </div>
        </section>
      </div>
    </div>

    <el-drawer
      v-model="editorVisible"
      size="480px"
      :title="isEdit ? '编辑流水' : '记一笔'"
    >
      <el-form label-position="top">
        <el-form-item label="类型">
          <el-radio-group v-model="form.type">
            <el-radio-button :value="2">支出</el-radio-button>
            <el-radio-button :value="1">收入</el-radio-button>
          </el-radio-group>
        </el-form-item>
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
          <el-form-item label="日期">
            <el-date-picker
              v-model="form.entryDate"
              type="date"
              value-format="YYYY-MM-DD"
              style="width: 100%"
            />
          </el-form-item>
        </div>
        <el-form-item label="账本">
          <el-select v-model="form.bookId" style="width: 100%">
            <el-option
              v-for="book in books"
              :key="book.id"
              :label="book.name"
              :value="book.id"
            />
          </el-select>
        </el-form-item>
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
            :rows="3"
            maxlength="200"
            placeholder="这笔钱花在哪里"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editorVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveEntry">
          {{ isEdit ? "保存修改" : "保存" }}
        </el-button>
      </template>
    </el-drawer>

    <el-dialog v-model="bookDialog" title="新建账本" width="400px">
      <el-form label-position="top">
        <el-form-item label="账本名称" required>
          <el-input
            v-model="bookForm.name"
            placeholder="例如：日常开销"
            maxlength="40"
          />
        </el-form-item>
        <el-form-item label="说明">
          <el-input
            v-model="bookForm.description"
            type="textarea"
            :rows="2"
            maxlength="120"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="bookDialog = false">取消</el-button>
        <el-button type="primary" :loading="bookSaving" @click="saveBook">
          创建账本
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped lang="scss">
.ledger-day-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding-bottom: 8px;
  border-bottom: 1px solid #f0f1f6;
}

.ledger-day {
  font-size: 13px;
  font-weight: 650;
  color: var(--lr-ink);
}

.ledger-entry {
  display: flex;
  gap: 12px;
  align-items: center;
  padding: 13px 2px;
  border-bottom: 1px solid #f4f5f9;
}

.ledger-entry:last-child {
  border-bottom: 0;
}

.ledger-amount {
  min-width: 86px;
  font-size: 15px;
  font-weight: 650;
  text-align: right;
}
</style>
