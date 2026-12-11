/**
 * 业务域类型（对应 lifeRecord-server 各模块 VO）
 *
 * 枚举契约（D17）：后端 JSON 输出 int code（@JsonValue），
 * 前端提交也用 int code（@JsonCreator fromCode）。取值见 src/constants/enums.ts。
 */

export type Id = string;

// ==================== 用户 ====================

/** 当前账号完整资料（/users/profile） */
export interface UserProfile {
  id: Id;
  nickname: string;
  avatarPath?: string;
  /** 0=未知 1=男 2=女 */
  gender: number;
  phone?: string;
  signature?: string;
  birthday?: string;
  diaryCount: number;
  createdAt?: string;
}

/** 更新资料请求体（PUT /users/profile/update） */
export interface UserProfileUpdatePayload {
  nickname?: string;
  avatarPath?: string;
  gender?: number;
  birthday?: string;
  signature?: string;
}

/** 他人公开主页（/users/public/{accountId}） */
export interface PublicUserProfile {
  id: Id;
  nickname: string;
  avatarPath?: string;
  signature?: string;
  createdAt?: string;
  publicDiaryCount: number;
}

// ==================== 日记 ====================

/** 日记列表/详情共用结构（DiaryVO） */
export interface DiaryItem {
  id: Id;
  authorId?: Id;
  authorNickname?: string;
  authorAvatar?: string;
  title: string;
  content: string;
  recordDate: string;
  weather?: string;
  mood?: string;
  /** 1=私有 2=共享 3=公开 */
  visibility: number;
  likeCount: number;
  /** 当前用户是否已点赞（详情接口返回；列表场景后端不返回该字段） */
  liked?: boolean;
  commentCount: number;
  viewCount?: number;
  mediaPaths: string[];
  /** "x 天前" 类标签（那年今日场景） */
  ageLabel?: string;
  locationName?: string;
  address?: string;
  province?: string;
  city?: string;
  district?: string;
  latitude?: number;
  longitude?: number;
  /** 1=当前定位 2=手动选择 */
  locationSourceType?: number;
  /** 标签 ID 列表（后端 DiaryVO.tagIds） */
  tagIds?: Id[];
  /** 兼容字段：后端不返回，仅本地组合（见 diary/detail） */
  tags?: Array<{ id: Id; name: string }>;
}

/** 足迹地图点位（GET /diaries/footprint） */
export interface FootprintPoint {
  id: Id;
  title?: string;
  recordDate?: string;
  latitude: number;
  longitude: number;
  /** 1=当前定位（WGS-84） 2=手动填写；地图展示前按它决定是否转 GCJ-02 */
  locationSourceType?: number;
  locationName?: string;
  address?: string;
  province?: string;
  city?: string;
  district?: string;
  /** 后端归一化后的地点键，相同即视为同一地点 */
  placeKey?: string;
  /** 封面图（OSS 相对路径，展示时用 ossUrl 拼接） */
  coverImage?: string | null;
  images?: string[];
  imageCount?: number;
  videoCount?: number;
}

/** 足迹统计：前三项是全量口径，filteredCount 是当前筛选下的日记数 */
export interface FootprintStats {
  locatedCount: number;
  cityCount: number;
  placeCount: number;
  filteredCount: number;
}

export interface FootprintCity {
  name: string;
  province?: string;
  count: number;
}

/** GET /diaries/footprint 的完整返回 */
export interface DiaryFootprint {
  stats: FootprintStats;
  provinces: string[];
  cities: FootprintCity[];
  truncated: boolean;
  points: FootprintPoint[];
}

/** 相册弹窗按需数据（GET /diaries/footprint/details） */
export interface FootprintDetail {
  id: Id;
  excerpt?: string;
  images?: string[];
}

export type FootprintContentType = 'ALL' | 'IMAGE' | 'VIDEO'

/** 日记附件（IMAGE=1 / VIDEO=2 / AUDIO=3） */
export interface DiaryMediaInput {
  mediaType: number;
  filePath: string;
  sortOrder: number;
}

/** 日记定位（sourceType：1=当前定位 2=手动选择） */
export interface DiaryLocationInput {
  locationName?: string;
  address?: string;
  province?: string;
  city?: string;
  district?: string;
  latitude?: number;
  longitude?: number;
  sourceType?: number;
}

/** 当前天气实况（GET /weather/current） */
export interface WeatherNow {
  /** 天气现象（腾讯原文，如 晴/多云/小雨） */
  text?: string;
  /** 温度 ℃ */
  temperature?: number;
  /** 湿度 % */
  humidity?: number;
  /** 风向风力（如 东风 <3级） */
  wind?: string;
  /** 行政区划代码 */
  adcode?: string;
}

/** 新建/编辑日记请求体（CreateDiaryRequest） */
export interface CreateDiaryPayload {
  title: string;
  content: string;
  recordDate: string;
  weather?: string;
  mood?: string;
  visibility: number;
  location?: DiaryLocationInput;
  mediaList: DiaryMediaInput[];
  tagIds?: Id[];
}

/** 日记评论 */
export interface DiaryComment {
  id: Id;
  diaryId: Id;
  accountId: Id;
  parentId?: Id;
  content: string;
  nickname?: string;
  avatarPath?: string;
  createdAt: string;
}

// ==================== 记账 ====================

/** 账本 */
export interface LedgerBook {
  id: Id;
  name: string;
  description?: string;
  /** 累计笔数（账本管理页统计） */
  entryCount?: number;
  /** 本月支出金额（账本管理页统计） */
  monthExpense?: number;
}

/** 记账流水（type：1=收入 2=支出） */
export interface LedgerEntry {
  id: Id;
  bookId?: Id;
  type: number;
  amount: number;
  entryDate: string;
  remark?: string;
  imagePath?: string;
  tagIds?: Id[];
  tags?: Array<{ id: Id; name: string; color?: string }>;
}

/** 记账流水请求体 */
export interface LedgerEntryPayload {
  bookId: Id;
  type: number;
  amount: number;
  entryDate: string;
  remark?: string;
  imagePath?: string;
  tagIds?: Id[];
}

/** 区间统计（周/月/年共用） */
export interface PeriodStatistics {
  startDate: string;
  endDate: string;
  type: number;
  totalAmount: number;
  dailyAverage: number;
  previousTotal: number;
  balance: number;
  dailyTrend: Array<{ date: string; amount: number }>;
  categories: Array<{ tagId?: Id; tagName: string; amount: number; ratio: number }>;
}

/** 年度标签统计 */
export interface LedgerYearStatistics {
  year: number;
  items: Array<{ tagId: Id; tagName?: string; amount: number; ratio: number }>;
}

// ==================== 标签 ====================

/** 用户标签（moduleType：1=日记 2=记账；ledgerType：1=支出 2=收入） */
export interface TagItem {
  id: Id;
  templateId?: Id;
  name: string;
  color?: string;
  icon?: string;
  moduleType: number;
  ledgerType?: number;
}

// ==================== 打卡 ====================

/** 打卡任务（列表态含最近一次记录摘要） */
export interface CheckinTask {
  id: Id;
  name: string;
  description?: string;
  startDate?: string;
  totalCount: number;
  latestCheckedAt?: string;
  remark?: string;
  mediaPaths?: string[];
  mood?: string;
  tagNames?: string[];
}

/** 创建打卡任务请求体 */
export interface CreateCheckinTaskPayload {
  name: string;
  description?: string;
  startDate: string;
}

/** 打卡记录附件（仅 IMAGE=1） */
export interface CheckinMediaItem {
  mediaType: number;
  filePath: string;
  sortOrder?: number;
}

/** 完成打卡请求体 */
export interface CheckinSubmitPayload {
  checkinDate?: string;
  remark?: string;
  mediaList?: CheckinMediaItem[];
  mood?: string;
  tagIds?: Id[];
}

/** 编辑打卡记录请求体 */
export interface CheckinUpdatePayload {
  remark?: string;
  mood?: string;
  tagIds?: number[];
  mediaList?: CheckinMediaItem[];
}

/** 打卡标签 */
export interface CheckinTag {
  id: Id;
  name: string;
  icon?: string;
  isSystem: boolean;
}

/** 某日打卡时间线（总次数 + 按时间排序记录） */
export interface CheckinDayDetail {
  date: string;
  totalCount: number;
  taskCount: number;
  records: Array<{
    id: Id;
    taskId: number;
    taskName: string;
    taskDescription?: string;
    checkedAt: string;
    remark?: string;
    mood?: string;
    mediaPaths?: string[];
    tagNames?: string[];
    tagIds?: number[];
    isMend?: boolean;
  }>;
}

/** 热力图（月维度） */
export interface HeatmapData {
  year: number;
  month: number;
  currentStreak: number;
  bestStreak: number;
  monthCheckinDays: number;
  monthTotalDays: number;
  days: Array<{ date: string; totalTasks: number; completedTasks: number }>;
}

/** 勋章 */
export interface Medal {
  id: Id;
  code: string;
  name: string;
  description: string;
  icon: string;
  /** STREAK/TOTAL/TIME/SPECIAL */
  category: string;
  difficulty: number;
  unlocked: boolean;
  unlockedAt?: string;
}

// ==================== 纪念日 ====================

export interface MemorialDay {
  id: Id;
  title: string;
  type: string;
  memorialDate: string;
  annualRepeat: boolean;
  remark?: string;
  remindAt?: string;
}

export interface MemorialDayPayload {
  title: string;
  type: string;
  memorialDate: string;
  annualRepeat?: boolean;
  remark?: string;
  remindAt?: string;
}

// ==================== 日历 / 那年今日 ====================

/** 月历某天摘要 */
export interface DaySummary {
  date: string;
  hasDiary: boolean;
  diaryCount: number;
  hasCheckin: boolean;
  checkinCount: number;
  memorialCount: number;
}

/** 近 N 天摘要（首页时间轴） */
export interface CalendarSummaryResult {
  year: number;
  month: number;
  days: DaySummary[];
}

/** 某天聚合详情（日记 + 打卡 + 纪念日） */
export interface CalendarDayDetail {
  date: string;
  diaries: DiaryItem[];
  checkins: CheckinTask[];
  memorialDays: MemorialDay[];
}

// ==================== 回收站 ====================

export interface RecycleBinItem {
  id: Id;
  /** 1=日记 2=记账流水 */
  resourceType: number;
  resourceId: Id;
  deletedAt: string;
  expireAt: string;
  title?: string;
  subtitle?: string;
}

// ==================== 提醒 ====================

/** 提醒设置（四开关，v2） */
export interface ReminderSetting {
  diaryReminderEnabled: boolean;
  ledgerDailyReminderEnabled: boolean;
  ledgerMonthlyReminderEnabled: boolean;
  memorialReminderEnabled: boolean;
}

/** 提醒投递设置（IM 机器人 webhook；webhookType 见 constants/enums 的 WebhookType） */
export interface NotifySetting {
  webhookType: number;
  webhookUrl?: string | null;
  enabled: boolean;
}

// ==================== 内容安全 ====================

export interface ContentCheckResult {
  safe: boolean;
  message?: string;
}

// ==================== AI ====================

export interface AiConversationSummary {
  id: Id;
  title?: string;
  updatedAt?: string;
}

export interface AiConversationMessage {
  id: Id;
  conversationId: Id;
  role: string;
  content: string;
  /** 思考型模型的推理过程（历史回显，assistant 轮可能有） */
  reasoning?: string;
  /** 解析型工具确认卡（契约 §6.1.2，历史回显：刷新后恢复卡片入口条） */
  aiCards?: AiCardFrame[];
  createdAt?: string;
}

/** 流式控制器（SSE 手动中断） */
export interface StreamController {
  close: () => void;
}

/** AI 工具执行过程帧（契约 §6.1.1：tool_call/tool_result 一一配对） */
export interface AiToolFrame {
  kind: 'tool_call' | 'tool_result';
  /** 工具名 */
  name: string;
  /** tool_call 时的入参；tool_result 时的结果摘要 */
  summary: string;
  /** 仅 tool_result：执行是否成功 */
  ok?: boolean;
}

/** AI 确认卡载荷帧（契约 §6.1.2 两段式：解析型工具 → 前端确认卡 → 用户确认走 REST） */
export interface AiCardFrame {
  /** 卡种类：bill=记账意图确认卡 / diary=日记草稿卡 */
  kind: 'bill' | 'diary';
  /** 卡载荷：bill 对齐 AiBillIntent / diary 对齐 AiDiaryDraft（@/types/ai） */
  payload: Record<string, unknown>;
}

export interface StreamAiChatOptions {
  conversationId?: string;
  message: string;
  onMessage: (text: string) => void;
  /** 思考型模型的推理（reasoning）增量，可选 */
  onReasoning?: (text: string) => void;
  /** 工具执行过程帧（B2 起：查账/意图解析等），可选 */
  onToolFrame?: (frame: AiToolFrame) => void;
  /** 解析型工具结构化确认卡载荷（B3 两段式），可选 */
  onAiCard?: (frame: AiCardFrame) => void;
  onDone?: () => void;
  onError?: (message: string) => void;
}

/** 账单分析 */
export interface BillAnalysisPayload {
  year?: number;
  month?: number;
  bookId?: Id;
}

// ==================== 生活周报 / 月报 ====================

/** 报告周期：week=上一个自然周 month=上一个自然月 custom=自定义区间 */
export type LifeReportPeriod = 'week' | 'month' | 'custom';

export interface LifeReportPayload {
  period: LifeReportPeriod;
  startDate?: string;
  endDate?: string;
  providerId?: Id;
  model?: string;
}

export interface LifeReportResult {
  id?: Id;
  period: string;
  startDate: string;
  endDate: string;
  title: string;
  summary: string;
  highlights?: string[];
  moodTrend?: string;
  spendingInsight?: string;
  checkinInsight?: string;
  nextAdvice?: string;
  diaryCount?: number;
  checkinCount?: number;
  memorialCount?: number;
  provider?: string;
  model?: string;
  createdAt?: string;
}

export interface LifeReportHistoryItem {
  id: Id;
  period: string;
  startDate: string;
  endDate: string;
  title: string;
  summary: string;
  createdAt?: string;
}

export interface BillAnalysisCategory {
  name: string;
  amount: number;
  ratio?: number;
}

export interface BillAnalysisResult {
  id?: Id;
  startDate?: string;
  endDate?: string;
  bookId?: Id;
  bookName?: string;
  entryCount?: number;
  totalIncome?: number;
  totalExpense?: number;
  balance?: number;
  expenseCategories?: BillAnalysisCategory[];
  incomeCategories?: BillAnalysisCategory[];
  summary: string;
  observations?: string[];
  risks?: string[];
  suggestions?: string[];
  createdAt?: string;
}

export interface BillAnalysisHistoryItem {
  id: Id;
  summary: string;
  /** 补充问题（后端 BillAnalysisHistoryVO.question） */
  question?: string;
  createdAt: string;
}
