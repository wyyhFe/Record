<script setup lang="ts">
import { computed, reactive, ref, watch } from "vue";
import { Bell, Refresh } from "@element-plus/icons-vue";
import { message } from "@/utils/message";
import { userFacingError } from "@/utils/errors";
import { confirmAction } from "@/utils/confirm";
import { formatDateTime } from "@/utils/format";
import LrPage from "@/components/lr/LrPage.vue";
import LrEmpty from "@/components/lr/LrEmpty.vue";
import LrAccountSelect from "@/components/lr/LrAccountSelect.vue";
import {
  getAdminReminderSettings,
  saveAdminReminderSettings,
  triggerReminder,
  getAdminNotifications,
  markAdminNotificationRead,
  markAllAdminNotificationsRead,
  type AdminNotificationVO,
  type ReminderSettingsVO
} from "@/api/admin";
import { useUserStoreHook } from "@/store/modules/user";

defineOptions({ name: "ReminderCenter" });

const userStore = useUserStoreHook();
const accountId = ref<string>(
  userStore.accountId ? String(userStore.accountId) : ""
);
const tab = ref<"settings" | "notifications">("settings");
const loading = ref(false);
const saving = ref(false);

const settings = reactive<ReminderSettingsVO>({
  diaryReminderEnabled: true,
  ledgerDailyReminderEnabled: true,
  ledgerMonthlyReminderEnabled: true,
  memorialReminderEnabled: true
});

const notifications = ref<AdminNotificationVO[]>([]);
const unreadOnly = ref(false);
const unreadCount = computed(
  () => notifications.value.filter(item => !item.readFlag).length
);

const SETTING_ROWS = [
  {
    key: "diaryReminderEnabled" as const,
    title: "日记提醒",
    desc: "当天还没有写日记时，在设定时间提醒账号。"
  },
  {
    key: "ledgerDailyReminderEnabled" as const,
    title: "每日记账提醒",
    desc: "每天固定时间提醒账号记录当日收支。"
  },
  {
    key: "ledgerMonthlyReminderEnabled" as const,
    title: "记账月报提醒",
    desc: "每月结束时提醒查看当月账目。"
  },
  {
    key: "memorialReminderEnabled" as const,
    title: "纪念日提醒",
    desc: "纪念日到来前提醒账号。"
  }
];

async function loadSettings() {
  if (!accountId.value) return;
  loading.value = true;
  try {
    const { code, data } = await getAdminReminderSettings(accountId.value);
    if (code === 0 && data) {
      settings.diaryReminderEnabled = data.diaryReminderEnabled !== false;
      settings.ledgerDailyReminderEnabled =
        data.ledgerDailyReminderEnabled !== false;
      settings.ledgerMonthlyReminderEnabled =
        data.ledgerMonthlyReminderEnabled !== false;
      settings.memorialReminderEnabled = data.memorialReminderEnabled !== false;
    }
  } finally {
    loading.value = false;
  }
}

async function loadNotifications() {
  if (!accountId.value) return;
  loading.value = true;
  try {
    const { code, data } = await getAdminNotifications({
      accountId: accountId.value,
      unreadOnly: unreadOnly.value,
      limit: 50
    });
    if (code === 0) notifications.value = data ?? [];
  } finally {
    loading.value = false;
  }
}

async function reload() {
  if (tab.value === "settings") await loadSettings();
  else await loadNotifications();
}

watch(accountId, reload, { immediate: true });
watch(tab, reload);
watch(unreadOnly, loadNotifications);

async function saveSettings() {
  saving.value = true;
  try {
    const { code, message: msg } = await saveAdminReminderSettings(
      accountId.value,
      { ...settings }
    );
    if (code === 0) message("提醒设置已保存", { type: "success" });
    else
      message(userFacingError(msg, "保存失败，请稍后重试"), { type: "error" });
  } finally {
    saving.value = false;
  }
}

const TRIGGERS = [
  { scene: "diary" as const, label: "触发日记提醒" },
  { scene: "ledger" as const, label: "触发每日记账提醒" },
  { scene: "monthly" as const, label: "触发记账月报" },
  { scene: "memorial" as const, label: "触发纪念日提醒" }
];

async function trigger(
  scene: "diary" | "ledger" | "monthly" | "memorial",
  label: string
) {
  const ok = await confirmAction(
    "将按当前提醒计划向已开启提醒的账号发送通知。",
    label,
    "开始发送"
  );
  if (!ok) return;
  const { code, data, message: msg } = await triggerReminder(scene);
  if (code === 0) {
    message(`发送完成：成功 ${data?.success ?? 0}，失败 ${data?.failed ?? 0}`, {
      type: "success"
    });
    if (tab.value === "notifications") loadNotifications();
  } else {
    message(userFacingError(msg, "触发失败，请稍后重试"), { type: "error" });
  }
}

async function markRead(item: AdminNotificationVO) {
  if (item.readFlag) return;
  const { code } = await markAdminNotificationRead(accountId.value, item.id);
  if (code === 0) {
    item.readFlag = true;
  }
}

async function markAll() {
  const { code } = await markAllAdminNotificationsRead(accountId.value);
  if (code === 0) {
    message("已全部标记为已读", { type: "success" });
    loadNotifications();
  }
}
</script>

<template>
  <LrPage
    title="提醒与通知"
    description="提醒计划决定什么时候提醒账号；站内通知是已经产生的消息。"
    accent="var(--lr-checkin)"
  >
    <section class="lr-surface">
      <div class="lr-toolbar">
        <LrAccountSelect v-model="accountId" />
        <el-radio-group v-model="tab">
          <el-radio-button value="settings">提醒设置</el-radio-button>
          <el-radio-button value="notifications">站内通知</el-radio-button>
        </el-radio-group>
        <span class="lr-toolbar-spacer" />
        <template v-if="tab === 'settings'">
          <el-button
            v-perms="'reminder:settings:save'"
            type="primary"
            :loading="saving"
            @click="saveSettings"
          >
            保存设置
          </el-button>
        </template>
        <template v-else>
          <span class="lr-muted" style="font-size: 12px">
            未读 {{ unreadCount }} 条
          </span>
          <el-switch v-model="unreadOnly" active-text="只看未读" />
          <el-button
            v-perms="'notification:read'"
            :disabled="!unreadCount"
            @click="markAll"
          >
            全部已读
          </el-button>
          <el-button
            :icon="Refresh"
            :loading="loading"
            @click="loadNotifications"
          >
            刷新
          </el-button>
        </template>
      </div>

      <div
        v-if="tab === 'settings'"
        v-loading="loading"
        class="reminder-settings"
      >
        <div v-for="row in SETTING_ROWS" :key="row.key" class="reminder-row">
          <div>
            <div class="lr-strong" style="font-size: 13.5px">
              {{ row.title }}
            </div>
            <div class="lr-muted" style="margin-top: 3px; font-size: 12px">
              {{ row.desc }}
            </div>
          </div>
          <el-switch v-model="settings[row.key]" />
        </div>

        <div class="reminder-trigger">
          <div>
            <div class="lr-strong" style="font-size: 13.5px">手动触发</div>
            <div class="lr-muted" style="margin-top: 3px; font-size: 12px">
              用于验证提醒链路；会按当前计划向已开启提醒的账号发送。
            </div>
          </div>
          <div v-perms="'reminder:trigger'" class="reminder-trigger-actions">
            <el-button
              v-for="item in TRIGGERS"
              :key="item.scene"
              size="small"
              @click="trigger(item.scene, item.label)"
            >
              {{ item.label }}
            </el-button>
          </div>
        </div>
      </div>

      <div v-else v-loading="loading" class="reminder-notifications">
        <div v-if="notifications.length === 0" class="lr-empty">
          <div class="lr-empty-icon"><Bell /></div>
          <div class="lr-empty-title">没有站内通知</div>
          <p class="lr-empty-desc">
            账号开启提醒后，到点产生的消息会出现在这里。
          </p>
        </div>
        <div
          v-for="item in notifications"
          :key="item.id"
          class="reminder-notice"
          :class="{ 'is-unread': !item.readFlag }"
          @click="markRead(item)"
        >
          <span class="reminder-notice-dot" />
          <div style="flex: 1; min-width: 0">
            <div
              class="lr-row"
              style="justify-content: space-between; gap: 12px"
            >
              <span class="lr-strong" style="font-size: 13px">{{
                item.title
              }}</span>
              <span class="lr-muted lr-num" style="font-size: 11.5px">
                {{ formatDateTime(item.createdAt) }}
              </span>
            </div>
            <div
              class="lr-muted"
              style="margin-top: 4px; font-size: 12.5px; line-height: 1.7"
            >
              {{ item.content }}
            </div>
          </div>
        </div>
      </div>
    </section>
  </LrPage>
</template>

<style scoped lang="scss">
.reminder-settings {
  padding: 6px 20px 20px;
}

.reminder-row {
  display: flex;
  gap: 24px;
  align-items: center;
  justify-content: space-between;
  padding: 16px 0;
  border-bottom: 1px solid var(--lr-line);
}

.reminder-trigger {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  align-items: center;
  justify-content: space-between;
  padding-top: 18px;
}

.reminder-trigger-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.reminder-notifications {
  min-height: 220px;
  padding: 6px 20px 16px;
}

.reminder-notice {
  display: flex;
  gap: 12px;
  padding: 14px 6px;
  cursor: pointer;
  border-bottom: 1px solid var(--lr-line);
}

.reminder-notice:last-child {
  border-bottom: 0;
}

.reminder-notice-dot {
  flex: 0 0 auto;
  width: 7px;
  height: 7px;
  margin-top: 7px;
  background: var(--lr-line-strong);
  border-radius: 50%;
}

.reminder-notice.is-unread .reminder-notice-dot {
  background: var(--lr-primary);
  box-shadow: 0 0 0 3px rgb(79 70 229 / 12%);
}

.reminder-notice:hover {
  background: var(--lr-surface-2);
}
</style>
