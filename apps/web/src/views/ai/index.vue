<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue';
import { showFailToast } from 'vant';
import { useRouter } from 'vue-router';

import {
  createAiConversation,
  deleteAiConversation,
  fetchAiConversationMessages,
  fetchAiConversations,
  renameAiConversation,
  streamAiChat,
} from '@/api/ai';
import { ApiError } from '@/api/request';
import { showSuccessToast } from 'vant';
import { createLedgerEntry } from '@/api/ledger-form';
import { fetchBooks } from '@/api/books';
import { createDiary } from '@/api/diary';
import { createTag, fetchUserTags } from '@/api/tag';
import { TagModule, Visibility } from '@/constants/enums';
import { formatDate } from '@/utils/format';
import AiBillConfirmCard from '@/components/ai/AiBillConfirmCard.vue';
import AiDiaryDraftCard from '@/components/ai/AiDiaryDraftCard.vue';
import AiMarkdown from '@/components/ai/AiMarkdown.vue';
import type { AiBillIntent, AiDiaryDraft } from '@/types/ai';
import AppButton from '@/components/ui/AppButton.vue';
import LineIcon from '@/components/ui/LineIcon.vue';
import type { AiConversationSummary, StreamController } from '@/types/domain';
import { ossThumb, uploadToOss } from '@/utils/oss';
import { startSpeechRecognition, takePhoto } from '@/platform';
import { parseBillImage } from '@/api/ai';
import { useAuthStore } from '@/stores/auth';
import ConversationDrawer from './component/ConversationDrawer.vue';

interface ToolFrameItem {
  name: string;
  summary: string;
  ok: boolean;
}

/** 确认卡条目：解析型工具下发的结构化载荷（bill=记账卡 / diary=日记卡） */
interface AiCardItem {
  kind: 'bill' | 'diary';
  payload: Record<string, unknown>;
}

interface ChatLine {
  role: 'user' | 'assistant';
  content: string;
  /** assistant 等待首包（思考中）状态 */
  pending?: boolean;
  /** 思考型模型的推理过程（sensenova/deepseek-r1 等），流式累积展示 */
  reasoning?: string;
  /** 思考面板是否展开（仅当有 reasoning 时有意义） */
  reasoningOpen?: boolean;
  /** 工具执行帧（tool_call 配对 tool_result），折叠条展示 */
  toolFrames?: ToolFrameItem[];
  /** 工具面板是否展开 */
  toolFramesOpen?: boolean;
  /** 解析型工具确认卡（契约 6.1.2 两段式），用户确认后走 REST 落库 */
  aiCards?: AiCardItem[];
}

const router = useRouter();
const authStore = useAuthStore();

const activeId = ref('');
const conversations = ref<AiConversationSummary[]>([]);
const lines = ref<ChatLine[]>([]);
const input = ref('');
const streaming = ref(false);
const loadingHistory = ref(false);
const loadingList = ref(false);
const showDrawer = ref(false);
const scroller = ref<HTMLDivElement | null>(null);
let controller: StreamController | null = null;

/** 是否已离开消息区底部（距底部 > 60px），控制「回到底部」按钮显隐 */
const awayFromBottom = ref(false);

/** 顶部标题跟随当前会话（无会话/新会话时回落「AI 助手」） */
const activeTitle = computed(() => {
  const current = conversations.value.find((item) => item.id === activeId.value);
  return current?.title?.trim() || 'AI 助手';
});

async function scrollToBottom(smooth: boolean | Event = false): Promise<void> {
  await nextTick();
  const el = scroller.value;
  if (el) {
    // smooth=点击「回到底部」时传入（原生 click 事件对象也视为 truthy），丝滑滚动；
    // 进入会话/流式跟底用瞬时定位，避免与加载/逐字渲染打架
    if (smooth) {
      el.scrollTo({ top: el.scrollHeight, behavior: 'smooth' });
    } else {
      el.scrollTop = el.scrollHeight;
    }
  }
}

/** 消息区滚动回调：仅更新「回到底部」按钮显隐，不阻塞滚动 */
function onScrollerScroll(): void {
  const el = scroller.value;
  if (!el) return;
  awayFromBottom.value = el.scrollHeight - el.scrollTop - el.clientHeight > 60;
}

async function loadConversations(): Promise<void> {
  loadingList.value = true;
  try {
    conversations.value = await fetchAiConversations();
  } catch (error) {
    if (!(error instanceof ApiError && error.code === 0)) {
      showFailToast('会话列表加载失败');
    }
  } finally {
    loadingList.value = false;
  }
}

async function openConversation(id: string): Promise<void> {
  activeId.value = id;
  loadingHistory.value = true;
  try {
    const messages = await fetchAiConversationMessages(id);
    lines.value = messages.map((message) => ({
      role: message.role === 'user' ? 'user' : 'assistant',
      content: message.content,
      // 历史思考过程回显：有 reasoning 才带折叠面板，默认收起
      reasoning: message.reasoning || '',
      reasoningOpen: false,
      // 历史确认卡回显：恢复入口条，点击可重新弹出卡片
      aiCards: message.aiCards?.length ? message.aiCards.map((c) => ({ kind: c.kind, payload: c.payload })) : undefined,
      pending: false,
    }));
    // 先切出 loading 再滚底：scrollToBottom 时消息列表必须已渲染，
    // 否则 scrollHeight 还是 loading 占位的高度，滚完消息一撑开就停在顶部
    loadingHistory.value = false;
    await scrollToBottom();
  } catch (error) {
    if (!(error instanceof ApiError && error.code === 0)) {
      showFailToast('会话内容加载失败');
    }
  } finally {
    loadingHistory.value = false;
  }
}

/** 进入页面：拉取会话列表并打开最近一条 */
async function initChat(): Promise<void> {
  await loadConversations();
  const latest = conversations.value[0];
  if (latest) {
    await openConversation(latest.id);
  } else {
    lines.value = [];
    activeId.value = '';
  }
}

/** 新建一条会话并切换过去 */
async function onCreateConversation(): Promise<void> {
  if (streaming.value) {
    controller?.close();
    controller = null;
    streaming.value = false;
  }
  try {
    const created = await createAiConversation();
    conversations.value.unshift(created);
    activeId.value = created.id;
    lines.value = [];
    input.value = '';
    showDrawer.value = false;
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '新建会话失败');
  }
}

function onSelectConversation(id: string): void {
  if (streaming.value) {
    controller?.close();
    controller = null;
    streaming.value = false;
  }
  void openConversation(id);
}

async function onDeleteConversation(id: string): Promise<void> {
  try {
    await deleteAiConversation(id);
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '删除失败');
    return;
  }
  const wasActive = id === activeId.value;
  conversations.value = conversations.value.filter((item) => item.id !== id);
  if (wasActive) {
    const next = conversations.value[0];
    if (next) {
      await openConversation(next.id);
    } else {
      activeId.value = '';
      lines.value = [];
    }
  }
}

async function onRenameConversation(payload: { id: string; title: string }): Promise<void> {
  try {
    await renameAiConversation(payload.id, payload.title);
    const target = conversations.value.find((item) => item.id === payload.id);
    if (target) {
      target.title = payload.title;
    }
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '重命名失败（后端接口待接入）');
  }
}

async function ensureConversation(): Promise<string> {
  if (activeId.value !== '') {
    return activeId.value;
  }
  const created = await createAiConversation();
  activeId.value = created.id;
  conversations.value.unshift(created);
  return created.id;
}

async function onSend(): Promise<void> {
  const text = input.value.trim();
  if (text === '' || streaming.value) {
    return;
  }
  input.value = '';
  nextTick(onChatInput);
  lines.value.push({ role: 'user', content: text });
  const assistantLine = reactive<ChatLine>({ role: 'assistant', content: '', pending: true });
  lines.value.push(assistantLine);
  streaming.value = true;
  await scrollToBottom();

  try {
    const id = await ensureConversation();
    controller = streamAiChat({
      conversationId: id,
      message: text,
      onMessage: (chunk) => {
        assistantLine.pending = false;
        assistantLine.content += chunk;
        void scrollToBottom();
      },
      onReasoning: (chunk) => {
        // 首个 reasoning 增量到达时自动展开思考面板（流式期间实时可见，像 DeepSeek-R1）
        if (!assistantLine.reasoning) {
          assistantLine.reasoningOpen = true;
        }
        assistantLine.reasoning = (assistantLine.reasoning ?? '') + chunk;
        void scrollToBottom();
      },
      onToolFrame: (frame) => {
        // 工具执行帧（契约 §6.1.1）：call 开新条目、result 回填结果（一一配对）
        assistantLine.pending = false;
        assistantLine.toolFrames ??= [];
        const last = assistantLine.toolFrames[assistantLine.toolFrames.length - 1];
        if (frame.kind === 'tool_call') {
          assistantLine.toolFrames.push({ name: frame.name, summary: '', ok: true });
        } else if (last && last.name === frame.name && last.summary === '') {
          last.summary = frame.summary;
          last.ok = frame.ok !== false;
        } else {
          // 兜底：没等到配对的 call（如断线重连），result 单独成条
          assistantLine.toolFrames.push({
            name: frame.name,
            summary: frame.summary,
            ok: frame.ok !== false,
          });
        }
        void scrollToBottom();
      },
      onAiCard: (frame) => {
        // 只挂上卡片，不在帧到达时弹窗。等本轮 done 再弹，避免正文还在流时挡住阅读
        assistantLine.aiCards ??= [];
        assistantLine.aiCards.push({ kind: frame.kind, payload: frame.payload });
      },
      onDone: () => {
        assistantLine.pending = false;
        streaming.value = false;
        controller = null;
        const card = assistantLine.aiCards?.[assistantLine.aiCards.length - 1];
        if (card) {
          openCard(assistantLine, card);
        }
        // 首轮对话后刷新列表，让新会话及其自动标题出现在侧边栏
        void loadConversations();
      },
      onError: (message) => {
        showFailToast(message);
        // 报错时移除还没产出任何内容的「思考中」气泡，避免假 loading 卡住
        const idx = lines.value.indexOf(assistantLine);
        if (idx !== -1 && assistantLine.content === '') {
          lines.value.splice(idx, 1);
        } else {
          assistantLine.pending = false;
        }
        streaming.value = false;
        controller = null;
      },
    });
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '发送失败');
    const idx = lines.value.indexOf(assistantLine);
    if (idx !== -1) {
      lines.value.splice(idx, 1);
    }
    streaming.value = false;
  }
}

function onStop(): void {
  controller?.close();
  controller = null;
  streaming.value = false;
}

// ── 千问式输入栏：语音占位 / autosize 输入框 / + 功能面板 ──

const chatInputEl = ref<HTMLTextAreaElement | null>(null);
/** 内容超出 4 行可视高度（被裁切滚动）时出现「展开」按钮 */
const inputOverflow = ref(false);
const showExpandEditor = ref(false);
const expandDraft = ref('');
const showPlusSheet = ref(false);
const billFileEl = ref<HTMLInputElement | null>(null);
const plusActions = [
  { name: '拍照记账', subname: '拍小票/账单截图，AI 识别后确认入账' },
  { name: '导入账单文件', subname: '支持 csv / excel，AI 解析后自动入账（即将上线）' }
];

/** 输入框 autosize：随内容增高至 4 行封顶（超出内部滚动），并检测是否需要展开按钮 */
function onChatInput(): void {
  const el = chatInputEl.value;
  if (!el) return;
  el.style.height = 'auto';
  el.style.height = `${Math.min(el.scrollHeight, 88)}px`;
  inputOverflow.value = el.scrollHeight > el.clientHeight + 2;
}

/** 语音输入：识别结果直接追加到输入框（原生走系统 STT，Web 走浏览器识别） */
const voiceListening = ref(false);
let stopVoice: (() => void) | null = null;

function onVoiceClick(): void {
  if (voiceListening.value) {
    stopVoice?.();
    return;
  }
  const stop = startSpeechRecognition(
    (text) => {
      input.value = input.value ? `${input.value} ${text}` : text;
      void nextTick(() => onChatInput());
    },
    () => {
      voiceListening.value = false;
      stopVoice = null;
    },
    (message) => {
      if (message) {
        showFailToast(message);
      }
    }
  );
  if (!stop) {
    showFailToast('当前环境不支持语音输入');
    return;
  }
  stopVoice = stop;
  voiceListening.value = true;
}

/** 大输入模式：近全屏编辑长文本 */
function openExpandEditor(): void {
  expandDraft.value = input.value;
  showExpandEditor.value = true;
}

function onExpandConfirm(): void {
  input.value = expandDraft.value;
  showExpandEditor.value = false;
  nextTick(() => onChatInput());
}

function onPlusSelect(action: { name: string }): void {
  showPlusSheet.value = false;
  if (action.name === '拍照记账') {
    void onPhotoBill();
    return;
  }
  billFileEl.value?.click();
}

/** 拍照记账：拍照 → OSS 上传 → 视觉模型解析 → 复用记账确认卡 */
const recognizingBill = ref(false);

async function onPhotoBill(): Promise<void> {
  if (recognizingBill.value) {
    return;
  }
  const photo = await takePhoto('camera');
  if (!photo) {
    return;
  }
  recognizingBill.value = true;
  try {
    const imagePath = await uploadToOss(photo.file, 'vision');
    const result = await parseBillImage(imagePath);
    if (!result.ok) {
      showFailToast(result.ambiguities?.[0] || '没认出账单信息，换张清晰的图试试');
      return;
    }
    appendBillCard({ ...result });
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '图片识别失败');
  } finally {
    recognizingBill.value = false;
    if (photo.previewUrl.startsWith('blob:')) {
      URL.revokeObjectURL(photo.previewUrl);
    }
  }
}

/** 账单文件选择：后端解析导入接口就绪前先校验并提示 */
function onBillFilePicked(event: Event): void {
  const target = event.target as HTMLInputElement;
  const file = target.files?.[0];
  target.value = '';
  if (!file) return;
  showFailToast('账单解析导入功能即将上线，敬请期待');
}

/** 卡片弹窗状态：当前展示的卡与所属行（确认/取消后从行里移除） */
const showCardPopup = ref(false);
const activeCard = ref<AiCardItem | null>(null);
let activeCardLine: ChatLine | null = null;

/** 入口条点击：弹出对应卡片 */
/** 拍照识别的结果直接落成一张 assistant 行 + 记账卡并弹窗（复用确认卡链路） */
function appendBillCard(payload: Record<string, unknown>): void {
  const line: ChatLine = reactive({
    role: 'assistant',
    content: '已识别这张图片，请确认账单信息：',
    pending: false,
    aiCards: [{ kind: 'bill', payload }]
  }) as ChatLine;
  lines.value.push(line);
  const card = line.aiCards?.[line.aiCards.length - 1];
  if (card) {
    openCard(line, card);
  }
  void scrollToBottom();
}

function openCard(line: ChatLine, card: AiCardItem): void {
  activeCardLine = line;
  activeCard.value = card;
  showCardPopup.value = true;
}

/** 关闭弹窗（取消或已处理） */
function closeCardPopup(): void {
  showCardPopup.value = false;
  activeCard.value = null;
  activeCardLine = null;
}

/** 从所属行移除当前弹窗中的卡（确认成功/取消共用） */
function removeActiveCard(): void {
  if (activeCardLine && activeCard.value) {
    const target = activeCard.value;
    activeCardLine.aiCards = activeCardLine.aiCards?.filter((c) => c !== target);
  }
  closeCardPopup();
}

/** 记账确认卡：核对后的载荷走普通 REST 建单（agent 永不写库），成功后移除卡 */
async function onBillConfirm(
  payload: { type: number; amount: number; entryDate: string; remark?: string },
): Promise<void> {
  let bookId: string;
  try {
    const page = await fetchBooks();
    const first = page.list?.[0];
    if (!first) {
      showFailToast('未找到账本，请先在记账页创建');
      return;
    }
    bookId = first.id;
  } catch {
    showFailToast('账本加载失败');
    return;
  }
  try {
    await createLedgerEntry({
      bookId,
      type: payload.type,
      amount: payload.amount,
      entryDate: payload.entryDate,
      remark: payload.remark,
      tagIds: [],
    });
    showSuccessToast('记账成功');
    removeActiveCard();
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '保存失败');
  }
}

/** 日记草稿一键写入：不再跳编辑页，对话页直接落库（今天/私密可见） */
async function onDiaryConfirm(): Promise<void> {
  const draft = (activeCard.value?.payload ?? {}) as unknown as AiDiaryDraft;
  // 屏幕上那段带 ## 标题 + blockquote 竖线的正文，是模型润色后的版本；payload.body
  // 只是工具回填的原始口语，跟屏幕对不上。写入以屏幕为准，回退才用 payload。
  const parts = activeCardLine ? diaryParts(activeCardLine) : { lead: '', body: '', tail: '' };
  const rendered = stripBlockquote(parts.body);
  const headingTitle = /^#{1,6}\s+(.+)$/m.exec(rendered)?.[1]?.trim() ?? '';
  const content = (stripDiaryMarkdown(rendered) || (draft.body ?? '')).trim();
  const body = content.replace(/^#{1,6}\s+.+$/gm, '').trim();
  if (body === '') {
    showFailToast('草稿正文为空');
    return;
  }
  // 标签：名字匹配已有日记标签直接复用，匹配不到的自动创建
  const tagIds: string[] = [];
  const names = (draft.suggestedTags ?? []).map((name) => name.trim()).filter(Boolean);
  if (names.length > 0) {
    try {
      const userTags = await fetchUserTags(1);
      const byName = new Map(userTags.map((tag) => [tag.name, tag]));
      for (const name of names) {
        const existing = byName.get(name);
        if (existing) {
          tagIds.push(existing.id);
          continue;
        }
        try {
          const created = await createTag({ name, moduleType: TagModule.DIARY });
          tagIds.push(created.id);
        } catch {
          // 建标签失败不阻塞写入
        }
      }
    } catch {
      // 标签加载失败不阻塞写入
    }
  }
  const title = (headingTitle.replace(/^[^\p{L}\p{N}]+/u, '').trim() || draft.title || '今日随笔').slice(0, 64);
  try {
    await createDiary({
      title,
      content: body,
      recordDate: formatDate(new Date()),
      mood: draft.moodHint ?? undefined,
      visibility: Visibility.PRIVATE,
      mediaList: [],
      tagIds,
    });
    showSuccessToast('已写入日记');
    removeActiveCard();
  } catch (error) {
    showFailToast(error instanceof ApiError ? error.message : '写入失败');
  }
}

/** 工具折叠条标题：执行中动态提示"上下文补充"（结合数据思考），完成后统计 */
function toolFramesLabel(frames: ToolFrameItem[]): string {
  const pendingCount = frames.filter((item) => item.summary === '').length;
  if (pendingCount > 0) {
    const pending = frames.find((item) => item.summary === '');
    const doing = pending ? toolCallLabel(pending.name) : '工具';
    return `正在${doing}，补充上下文…`;
  }
  return `已结合 ${frames.length} 项数据补充上下文`;
}

/**
 * 思考面板 title：流式期间固定文案（title 实时镜像推理内容会和展开的正文重复、
 * 且每个 token 都变宽导致气泡抖动，故只在完成后切换文案）
 */
function reasoningTitle(line: ChatLine): string {
  return line.pending && line.content === '' ? '深度思考中…' : '已深度思考';
}

/** 日记正文包进 markdown 引用，交给 blockquote 标签出左侧竖线，不另写 CSS */
function asBlockquote(text: string): string {
  return text
    .split('\n')
    .map((line) => (line.trim() === '' ? '>' : `> ${line}`))
    .join('\n');
}

/** 去掉 asBlockquote 加的引用前缀，还原成普通 markdown */
function stripBlockquote(text: string): string {
  return text
    .split('\n')
    .map((line) => (line.trim() === '>' ? '' : line.replace(/^>\s?/, '')))
    .join('\n')
    .trim();
}

/** 抽出 markdown 标题文本（剥 # 前缀和 emoji），用于写入时的日记标题 */
function stripDiaryMarkdown(text: string): string {
  return text
    .split('\n')
    .filter((line) => !/^\s*#{1,6}\s+/.test(line))
    .join('\n')
    .trim();
}

/** 模型常把「## 标题 正文」写在同一行，标题后强制换行，否则 blockquote 里标题不生效 */
function breakInlineHeading(text: string): string {
  return text.replace(
    /^(#{1,6}\s+(?:[\p{Extended_Pictographic}\uFE0F\u200D]+\s*)?[^\s，。！？\n]{1,16})\s+(?=\S)/gmu,
    '$1\n\n',
  );
}

/** 引导语不是日记正文：从正文末尾剥掉「请在卡片上点…」「如果想调整…」 */
function splitDiaryTail(text: string): { main: string; tail: string } {
  const match = /(?:请在(?:下方|预览)卡片|如果想调整)[\s\S]*$/.exec(text);
  if (!match || match.index === undefined || match.index <= 0) {
    return { main: text.trim(), tail: '' };
  }
  return { main: text.slice(0, match.index).trim(), tail: text.slice(match.index).trim() };
}

/**
 * 日记气泡拆分：说明在标题前，日记正文从第一个 markdown 标题起，引导语在正文之后。
 */
function diaryParts(line: ChatLine): { lead: string; body: string; tail: string } {
  const content = breakInlineHeading(line.content ?? '');
  const hasDiary = line.aiCards?.some((card) => card.kind === 'diary') ?? false;
  if (!hasDiary || content.trim() === '') {
    return { lead: content, body: '', tail: '' };
  }
  const match = /(^|\n)(#{1,6}\s+\S)/.exec(content);
  if (!match || match.index === undefined) {
    const peeled = splitDiaryTail(content.trim());
    return { lead: peeled.tail ? '' : peeled.main, body: peeled.tail ? peeled.main : '', tail: peeled.tail };
  }
  const start = match.index + (match[1] === '\n' ? 1 : 0);
  const peeled = splitDiaryTail(content.slice(start).trim());
  return {
    lead: content.slice(0, start).trim(),
    body: peeled.main,
    tail: peeled.tail,
  };
}

/** 工具名 → 中文提示（与 agent 工具名对齐） */
const TOOL_LABELS: Record<string, string> = {
  query_bill_summary: '查询账单汇总',
  parse_bill_intent: '解析记账意图',
  draft_diary: '生成日记草稿',
};

function toolCallLabel(name: string): string {
  return TOOL_LABELS[name] ?? name;
}

onMounted(initChat);
</script>

<template>
  <div class="relative flex h-screen flex-col overflow-hidden bg-page text-ink">
    <van-nav-bar fixed placeholder safe-area-inset-top>
      <template #title>
        <span class="chat-title">{{ activeTitle }}</span>
      </template>
      <template #left>
        <!-- 对齐 DeepSeek/千问：三横杠 + 新会话按钮 -->
        <div class="flex items-center">
          <button type="button" class="nav-icon-btn pressable" @click="showDrawer = true">
            <LineIcon name="list" :size="21" />
          </button>
          <button type="button" class="nav-icon-btn pressable" @click="onCreateConversation">
            <LineIcon name="plus" :size="21" />
          </button>
        </div>
      </template>
      <template #right>
        <!-- 设置入口已移入侧边栏底部 -->
        <AppButton size="small" variant="soft" @click="router.push('/ai/bill-analysis')">
          <template #icon>
            <LineIcon name="chart" :size="15" />
          </template>
          账单分析
        </AppButton>
      </template>
    </van-nav-bar>

    <div
      ref="scroller"
      class="relative flex-1 overflow-y-auto px-4 pb-4"
      @scroll.passive="onScrollerScroll"
    >
      <van-loading v-if="loadingHistory" class="py-16" vertical>加载中…</van-loading>

      <div v-else class="flex flex-col gap-4 pt-3">
        <div v-if="lines.length === 0" class="mt-10 text-center">
          <p class="text-caption text-ink-3">和 AI 聊聊你的生活记录、心情或理财想法</p>
          <div class="mt-5 flex justify-center gap-3">
            <AppButton size="small" variant="soft" @click="router.push('/ai/bill-analysis')">
              账单分析
            </AppButton>
            <AppButton size="small" variant="soft" @click="router.push('/ai/life-report')">
              生活周报
            </AppButton>
          </div>
        </div>

        <div
          v-for="(line, index) in lines"
          :key="index"
          class="flex gap-2"
          :class="line.role === 'user' ? 'flex-row-reverse' : 'flex-row'"
        >
          <!-- 只保留用户头像（登录用户自己上传的头像）；AI 侧不设头像 -->
          <img
            v-if="line.role === 'user' && authStore.avatarPath"
            :src="ossThumb(authStore.avatarPath, 160)"
            alt=""
            class="h-8 w-8 shrink-0 rounded-full object-cover"
          />
          <span
            v-else-if="line.role === 'user'"
            class="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-primary-soft text-[14px]"
          >
            🐱
          </span>
          <div
            class="whitespace-pre-wrap rounded-large px-3.5 py-2.5 text-[13px] leading-relaxed"
            :class="
              line.role === 'user'
                ? 'max-w-[78%] bg-primary text-white shadow-btn'
                : 'mr-10 min-w-0 flex-1 border border-line bg-surface text-ink shadow-card'
            "
          >
            <!-- 思考中占位：仅在尚无任何可展示内容（无推理/无工具/无正文）时出现 -->
            <span
              v-if="
                line.role === 'assistant' &&
                line.pending &&
                line.content === '' &&
                !line.reasoning &&
                !line.toolFrames?.length
              "
              class="flex items-center gap-1.5 text-ink-3"
            >
              <van-loading :size="14" />思考中…
            </span>
            <!-- 三段可组合：推理面板 / 工具折叠条 / 正文，互不排斥 -->
            <template v-else>
              <!-- 思考型模型：推理过程折叠面板（DeepSeek-R1 风格），title 实时跟随最新推理 -->
              <template v-if="line.role === 'assistant' && line.reasoning">
                <button
                  type="button"
                  class="pressable -my-0.5 mb-1.5 flex items-center gap-1 text-caption text-ink-3"
                  @click="line.reasoningOpen = !line.reasoningOpen"
                >
                  <van-loading v-if="line.pending && line.content === ''" :size="12" />
                  <LineIcon
                    v-else
                    name="chevRight"
                    :size="12"
                    class="transition-transform"
                    :class="line.reasoningOpen ? 'rotate-90' : ''"
                  />
                  {{ reasoningTitle(line) }}
                </button>
                <AiMarkdown
                  v-if="line.reasoningOpen"
                  class="reasoning-body border-l-2 border-line pl-2 text-caption leading-relaxed text-ink-3"
                  :text="line.reasoning"
                />
              </template>
              <!-- 工具执行折叠条（B2 接缝）：执行中 title 显示"上下文补充"动态提示 -->
              <template v-if="line.role === 'assistant' && line.toolFrames?.length">
                <button
                  type="button"
                  class="pressable -my-0.5 mb-1.5 flex items-center gap-1 text-caption text-ink-3"
                  @click="line.toolFramesOpen = !line.toolFramesOpen"
                >
                  <LineIcon
                    name="chevRight"
                    :size="12"
                    class="transition-transform"
                    :class="line.toolFramesOpen ? 'rotate-90' : ''"
                  />
                  {{ toolFramesLabel(line.toolFrames) }}
                </button>
                <ul
                  v-if="line.toolFramesOpen"
                  class="mb-1.5 space-y-1 border-l-2 border-line pl-2 text-caption"
                >
                  <li
                    v-for="(tf, tfIdx) in line.toolFrames"
                    :key="tfIdx"
                    class="flex items-start gap-1"
                  >
                    <span :class="tf.ok ? 'text-ink-3' : 'text-danger'">{{ tf.ok ? '✓' : '✕' }}</span>
                    <span class="text-ink-2">{{ toolCallLabel(tf.name) }}</span>
                    <span :class="tf.ok ? 'text-ink-3' : 'text-danger'">{{ tf.summary }}</span>
                  </li>
                </ul>
              </template>
              <!-- 解析型工具确认卡入口条（契约 6.1.2 两段式）：卡片本体在底部弹窗中展示，
                   H5 内联大卡观感突兀，气泡里只留可点入口，点击/自动弹出查看 -->
              <button
                v-for="(card, cardIdx) in line.aiCards"
                :key="`card-${cardIdx}`"
                type="button"
                class="pressable mb-1.5 flex w-full items-center gap-1.5 rounded-small border border-line bg-surface-soft px-2.5 py-2 text-caption text-ink-2"
                @click="openCard(line, card)"
              >
                <span class="text-base leading-none">{{ card.kind === 'bill' ? '🧾' : '📝' }}</span>
                <span class="min-w-0 flex-1 truncate text-left">
                  {{ card.kind === 'bill' ? 'AI 生成了记账确认单，点击核对保存' : 'AI 生成了日记草稿，点击查看编辑' }}
                </span>
                <span class="text-ink-4">›</span>
              </button>
              <!-- 日记：说明与正文拆开。正文用 blockquote 标签出左侧竖线 -->
              <template v-if="line.role === 'assistant' && diaryParts(line).body">
                <AiMarkdown v-if="diaryParts(line).lead" :text="diaryParts(line).lead" />
                <AiMarkdown :text="asBlockquote(diaryParts(line).body)" />
                <AiMarkdown v-if="diaryParts(line).tail" class="mt-2" :text="diaryParts(line).tail" />
              </template>
              <!-- 正文 markdown 渲染：AI 返回的加粗/斜体/列表/代码块按样式展示，不裸吐符号 -->
              <AiMarkdown v-else-if="line.content" :text="line.content" />
            </template>
          </div>
        </div>
      </div>
    </div>

    <!-- 确认卡弹窗：账单核对 / 日记草稿，确认后走 REST 落库（agent 永不写库） -->
    <van-popup
      v-model:show="showCardPopup"
      position="bottom"
      round
      :style="{ maxHeight: '82vh', overflowY: 'auto' }"
    >
      <div v-if="activeCard" class="p-3">
        <AiBillConfirmCard
          v-if="activeCard.kind === 'bill'"
          :intent="activeCard.payload as unknown as AiBillIntent"
          @confirm="onBillConfirm"
          @cancel="closeCardPopup"
        />
        <AiDiaryDraftCard
          v-else
          :draft="activeCard.payload as unknown as AiDiaryDraft"
          @confirm="onDiaryConfirm"
          @cancel="closeCardPopup"
        />
      </div>
    </van-popup>

    <!-- 回到底部：离开消息区底部时出现，底部居中悬浮 -->
    <Transition name="to-bottom">
      <button
        v-if="awayFromBottom"
        type="button"
        class="to-bottom-btn pressable"
        aria-label="回到底部"
        @click="scrollToBottom(true)"
      >
        <svg viewBox="0 0 24 24" fill="none" stroke-linecap="round" stroke-linejoin="round">
          <path d="M12 5v14" />
          <path d="M19 12l-7 7-7-7" />
        </svg>
      </button>
    </Transition>

    <div class="chat-input-bar shrink-0 border-t border-line bg-surface px-3 pt-2.5">
      <!-- 千问式输入栏：左语音 / 中间多行输入框 / 右 + 与发送 -->
      <div class="flex items-end gap-1.5">
        <button
          type="button"
          class="pressable mb-1 flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-surface-hover text-ink-2"
          aria-label="语音输入"
          @click="onVoiceClick"
        >
          <LineIcon name="mic" :size="18" />
        </button>

        <div class="relative min-w-0 flex-1 rounded-large border border-line bg-page px-3 py-1.5">
          <textarea
            ref="chatInputEl"
            v-model="input"
            class="chat-input block w-full resize-none bg-transparent text-body leading-relaxed outline-none placeholder:text-ink-4"
            rows="1"
            placeholder="继续和 AI 聊聊…"
            @input="onChatInput"
          />
          <!-- 内容超出 4 行出现：点击进入大输入模式编辑长文本 -->
          <button
            v-if="inputOverflow"
            type="button"
            class="pressable absolute bottom-1 right-1 flex h-6 w-6 items-center justify-center rounded-full bg-surface text-ink-3 shadow-sm"
            aria-label="展开输入"
            @click="openExpandEditor"
          >
            <LineIcon name="expand" :size="14" />
          </button>
        </div>

        <button
          type="button"
          class="pressable mb-1 flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-surface-hover text-ink-2"
          aria-label="更多功能"
          @click="showPlusSheet = true"
        >
          <span class="text-[20px] leading-none">＋</span>
        </button>

        <button
          v-if="streaming"
          class="pressable mb-1 flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-surface-hover text-danger"
          type="button"
          @click="onStop"
        >
          <LineIcon name="close" :size="17" />
        </button>
        <button
          v-else
          class="mb-1 flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-primary text-white shadow-btn disabled:opacity-40"
          type="button"
          :disabled="input.trim() === ''"
          @click="onSend"
        >
          <LineIcon name="send" :size="18" />
        </button>
      </div>
    </div>

    <!-- + 功能面板：账单文件解析导入（后端接口就绪后接入） -->
    <van-action-sheet
      v-model:show="showPlusSheet"
      :actions="plusActions"
      cancel-text="取消"
      @select="onPlusSelect"
    />
    <input
      ref="billFileEl"
      type="file"
      accept=".csv,.xlsx,.xls"
      class="hidden"
      @change="onBillFilePicked"
    />

    <!-- 大输入模式：长文本近全屏编辑，确认后回填输入框 -->
    <van-popup v-model:show="showExpandEditor" position="bottom" :style="{ height: '72vh' }">
      <div class="flex h-full flex-col p-4">
        <div class="mb-2 flex items-center justify-between">
          <button type="button" class="pressable text-body text-ink-3" @click="showExpandEditor = false">取消</button>
          <p class="text-body font-bold text-ink">编辑内容</p>
          <button
            type="button"
            class="pressable text-body font-semibold"
            :class="expandDraft.trim() === '' ? 'text-ink-4' : 'text-primary'"
            @click="onExpandConfirm"
          >
            完成
          </button>
        </div>
        <textarea
          v-model="expandDraft"
          class="flex-1 resize-none rounded-large border border-line bg-page p-3 text-body leading-relaxed outline-none"
          placeholder="输入内容…"
        />
      </div>
    </van-popup>

    <!-- 历史会话侧边栏 -->
    <ConversationDrawer
      v-model:show="showDrawer"
      :conversations="conversations"
      :active-id="activeId"
      :loading="loadingList"
      @select="onSelectConversation"
      @create="onCreateConversation"
      @delete="onDeleteConversation"
      @rename="onRenameConversation"
    />
  </div>
</template>

<style scoped>
/* 导航栏内容区不需要像内容区域一样的左右内边距 */
:deep(.van-nav-bar__content) {
  padding: 0 4px;
}

.nav-icon-btn {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 32px;
  height: 32px;
  color: var(--color-ink);
}

/* 顶部会话标题：居中 + 超长省略 */
.chat-title {
  display: inline-block;
  max-width: 160px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  vertical-align: middle;
}

/* 底部输入区：兜住 iOS 安全区，避免被 home 条遮挡 */
.chat-input-bar {
  padding-bottom: calc(10px + env(safe-area-inset-bottom));
}

/* 多行输入框：autosize 由 onChatInput 控制 height，最大约 4 行（88px），超出内部滚动 */
.chat-input {
  max-height: 88px;
  overflow-y: auto;
  overscroll-behavior: contain;
}

/* 深度思考面板：限制最大高度，超长内容内部滚动，不撑爆整个气泡 */
.reasoning-body {
  max-height: 160px;
  overflow-y: auto;
  overscroll-behavior: contain;
}

/* 回到底部：底部居中悬浮于输入栏上方 */
.to-bottom-btn {
  position: absolute;
  bottom: calc(86px + env(safe-area-inset-bottom));
  left: 50%;
  z-index: 5;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 34px;
  height: 34px;
  background: var(--color-surface);
  border: 1px solid var(--color-line);
  border-radius: 50%;
  box-shadow: 0 6px 18px rgb(26 26 34 / 12%);
  cursor: pointer;
  transform: translateX(-50%);
}

.to-bottom-btn:active {
  transform: translateX(-50%) scale(0.9);
}

.to-bottom-btn svg {
  width: 16px;
  height: 16px;
  stroke: var(--color-ink-2);
  stroke-width: 1.8;
}

.to-bottom-enter-active,
.to-bottom-leave-active {
  transition:
    opacity 180ms ease,
    transform 180ms ease;
}

.to-bottom-enter-from,
.to-bottom-leave-to {
  opacity: 0;
  transform: translateX(-50%) scale(0.7) translateY(8px);
}
</style>
