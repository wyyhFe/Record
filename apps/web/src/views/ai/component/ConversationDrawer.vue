<script setup lang="ts">
/**
 * AI 历史会话侧边栏（左侧抽屉）。
 * 对标 DeepSeek / 千问 App：顶部「新建会话」+ 历史列表（点击切换、右侧「三个点」唤出重命名/删除）。
 * 仅负责展示与交互，数据请求由父组件（views/ai/index.vue）通过事件回调完成。
 */
import { ref } from 'vue'
import { showConfirmDialog } from 'vant'
import { useRouter } from 'vue-router'

import LineIcon from '@/components/ui/LineIcon.vue'
import type { AiConversationSummary } from '@/types/domain'
import { formatShortDateTime } from '@/utils/format'

const props = defineProps<{
  /** 抽屉显隐（v-model:show） */
  show: boolean
  /** 历史会话列表（按 updatedAt 倒序） */
  conversations: AiConversationSummary[]
  /** 当前激活会话 ID */
  activeId: string
  /** 列表加载中 */
  loading: boolean
}>()

const emit = defineEmits<{
  'update:show': [value: boolean]
  select: [conversationId: string]
  create: []
  delete: [conversationId: string]
  rename: [payload: { id: string; title: string }]
}>()

const router = useRouter()

/** 重命名弹窗状态 */
const renameShow = ref(false)
const renameId = ref('')
const renameTitle = ref('')

/** 当前展开「三个点」菜单的会话 ID（同一时间只展开一个） */
const menuId = ref('')

function close(): void {
  emit('update:show', false)
}

function onSelect(id: string): void {
  if (id === props.activeId) {
    close()
    return
  }
  emit('select', id)
  close()
}

function toggleMenu(id: string): void {
  menuId.value = menuId.value === id ? '' : id
}

function closeMenu(): void {
  menuId.value = ''
}

function goSettings(): void {
  close()
  router.push('/ai/model-settings')
}

function onRename(item: AiConversationSummary): void {
  closeMenu()
  renameId.value = item.id
  renameTitle.value = item.title ?? ''
  renameShow.value = true
}

/**
 * van-dialog before-close：confirm 时校验非空并触发 rename，其余动作直接关闭。
 * 返回 true 表示允许关闭弹窗。
 */
function onRenameDialogClose(action: string): boolean {
  if (action !== 'confirm') {
    return true
  }
  const title = renameTitle.value.trim()
  if (title === '') {
    return false
  }
  emit('rename', { id: renameId.value, title })
  return true
}

async function onDelete(item: AiConversationSummary): Promise<void> {
  closeMenu()
  try {
    await showConfirmDialog({
      title: '删除会话',
      message: `确定删除「${item.title || '该会话'}」吗？删除后不可恢复。`
    })
  } catch {
    return
  }
  emit('delete', item.id)
}
</script>

<template>
  <van-popup
    :show="show"
    position="left"
    class="conv-drawer"
    :style="{ width: '80%' }"
    teleport="body"
    @update:show="(v: boolean) => emit('update:show', v)"
  >
    <div class="flex h-full flex-col bg-surface">
      <!-- 头部：标题 + 新建会话 -->
      <div class="shrink-0 border-b border-line px-4 pt-4 pb-3">
        <div class="mb-3 flex items-center justify-between">
          <span class="text-section font-bold text-ink">历史会话</span>
          <button type="button" class="pressable text-ink-3" @click="close">
            <LineIcon name="close" :size="18" />
          </button>
        </div>
        <button
          type="button"
          class="pressable flex h-10 w-full items-center justify-center gap-1.5 rounded-medium bg-primary-soft text-body font-semibold text-primary"
          @click="emit('create')"
        >
          <LineIcon name="plus" :size="16" />
          新建会话
        </button>
      </div>

      <!-- 历史列表 -->
      <div class="flex-1 overflow-y-auto px-2.5 py-2" @click="closeMenu">
        <van-loading v-if="loading" class="py-12" vertical>加载中…</van-loading>

        <p
          v-else-if="conversations.length === 0"
          class="px-6 py-12 text-center text-caption text-ink-3"
        >
          还没有历史会话
        </p>

        <template v-else>
          <div
            v-for="item in conversations"
            :key="item.id"
            class="conv-item flex cursor-pointer items-center gap-2.5 rounded-medium px-3 py-2.5"
            :class="item.id === activeId ? 'conv-item--active' : ''"
            @click="onSelect(item.id)"
          >
            <span
              class="flex h-7 w-7 shrink-0 items-center justify-center rounded-small"
              :class="item.id === activeId ? 'bg-primary text-white' : 'bg-surface-soft text-ink-3'"
            >
              <LineIcon name="chat" :size="14" />
            </span>
            <div class="min-w-0 flex-1">
              <p
                class="ellipsis text-body"
                :class="item.id === activeId ? 'font-semibold text-primary' : 'text-ink'"
              >
                {{ item.title || '新会话' }}
              </p>
              <p class="mt-0.5 text-meta text-ink-4">
                {{ formatShortDateTime(item.updatedAt) }}
              </p>
            </div>

            <!-- 右侧「三个点」菜单（参考 DeepSeek / 千问） -->
            <van-popover
              :show="menuId === item.id"
              placement="bottom-end"
              class="conv-popover"
              teleport="body"
              @update:show="(v: boolean) => { if (!v) closeMenu() }"
            >
              <div class="conv-menu" @click.stop>
                <button
                  type="button"
                  class="conv-menu__item"
                  @click.stop="onRename(item)"
                >
                  <LineIcon name="pen" :size="15" />
                  重命名
                </button>
                <button
                  type="button"
                  class="conv-menu__item conv-menu__item--danger"
                  @click.stop="onDelete(item)"
                >
                  <LineIcon name="trash" :size="15" />
                  删除
                </button>
              </div>
              <template #reference>
                <button
                  type="button"
                  class="pressable flex h-7 w-7 shrink-0 items-center justify-center rounded-small text-ink-4"
                  :class="menuId === item.id ? 'bg-surface-hover text-ink-2' : ''"
                  @click.stop="toggleMenu(item.id)"
                >
                  <LineIcon name="more" :size="18" />
                </button>
              </template>
            </van-popover>
          </div>
        </template>
      </div>

      <!-- 底部：设置入口（从导航栏移入） -->
      <button
        type="button"
        class="pressable flex shrink-0 items-center gap-2.5 border-t border-line px-4 py-3.5 text-body text-ink-2"
        @click="goSettings"
      >
        <LineIcon name="settings" :size="18" />
        模型设置
      </button>
    </div>

    <!-- 重命名弹窗（teleport 到 body，独立于抽屉渲染） -->
    <van-dialog
      v-model:show="renameShow"
      title="重命名会话"
      show-cancel-button
      teleport="body"
      :before-close="onRenameDialogClose"
    >
      <div class="px-4 py-3">
        <van-field
          v-model="renameTitle"
          placeholder="输入新名称"
          maxlength="30"
          class="rounded-medium border border-line"
        />
      </div>
    </van-dialog>
  </van-popup>
</template>

<style scoped>
.conv-drawer {
  height: 100%;
}

.conv-item {
  margin-bottom: 2px;
  transition: background-color 0.15s ease;
}

.conv-item--active {
  background: var(--color-primary-soft, rgb(79 70 229 / 10%));
}

.conv-menu {
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 4px;
  min-width: 104px;
}

.conv-menu__item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 9px 12px;
  border: 0;
  background: transparent;
  color: var(--color-ink-2, #5a5e6b);
  font-size: 13px;
  line-height: 1.2;
  border-radius: 8px;
  cursor: pointer;
}

.conv-menu__item:active {
  background: var(--color-surface-hover, #eef0f5);
}

.conv-menu__item--danger {
  color: var(--color-danger, #ef4444);
}
</style>

<style>
/* popover 的可见盒子是 vant 的 .van-popover__content（外层根只是透明定位层）。
   直接锁定 content 盒子的圆角，别给外层根加背景/描边，否则会多画一个盒子变成「双圆角」。 */
.conv-popover .van-popover__content {
  border-radius: 12px;
}
</style>