<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'

import { ApiError } from '@/api/request'
import {
  createTag,
  createTagFromTemplate,
  deleteTag,
  fetchTagTemplates,
  fetchUserTags
} from '@/api/tag'
import AppCard from '@/components/ui/AppCard.vue'
import AppEmpty from '@/components/ui/AppEmpty.vue'
import AppPageHead from '@/components/ui/AppPageHead.vue'
import { TagModule } from '@/constants/enums'
import type { TagItem } from '@/types/domain'
import { confirmAction } from '@/utils/dialog'
import { ElMessage } from 'element-plus'

const router = useRouter()

const moduleOptions = [
  { label: '日记标签', value: TagModule.DIARY },
  { label: '记账标签', value: TagModule.LEDGER }
]

const moduleType = ref<number>(TagModule.DIARY)
const myTags = ref<TagItem[]>([])
const templates = ref<TagItem[]>([])
const loading = ref(false)
const creating = ref(false)
const newName = ref('')

async function load(): Promise<void> {
  loading.value = true
  try {
    const [mine, all] = await Promise.all([
      fetchUserTags(moduleType.value),
      fetchTagTemplates(moduleType.value)
    ])
    myTags.value = mine
    templates.value = all
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '加载失败')
  } finally {
    loading.value = false
  }
}

async function onAddFromTemplate(template: TagItem): Promise<void> {
  try {
    await createTagFromTemplate(template.id, moduleType.value)
    await load()
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '添加失败')
  }
}

async function onCreate(): Promise<void> {
  if (newName.value.trim().length === 0) {
    ElMessage('请输入标签名')
    return
  }
  try {
    await createTag({ name: newName.value.trim(), moduleType: moduleType.value })
    creating.value = false
    newName.value = ''
    await load()
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '创建失败')
  }
}

async function onDelete(id: string): Promise<void> {
  if (!(await confirmAction({ title: '删除标签', message: '删除后日记/流水上的该标签也会移除，确定删除？', danger: true }))) {
    return
  }
  try {
    await deleteTag(id)
    await load()
  } catch (error) {
    ElMessage(error instanceof ApiError ? error.message : '删除失败')
  }
}

function onChangeModule(value: string | number): void {
  moduleType.value = Number(value)
  void load()
}

onMounted(load)
</script>

<template>
  <div class="page-shell">
    <AppPageHead :title="'标签管理'" sub="管理日记与记账的标签">
      <el-button plain @click="router.back()">返回</el-button>
      <el-button type="primary" @click="creating = true">＋ 新建</el-button>
    </AppPageHead>

    <el-segmented :model-value="moduleType" :options="moduleOptions" class="mb-4" @change="onChangeModule" />

    <AppEmpty v-if="loading" text="加载中…" icon="⏳" />

    <template v-else>
      <AppCard class="mb-5">
        <div class="section-row">
          <h3 class="text-headline font-bold text-ink">我的标签</h3>
          <span class="text-meta text-ink-3">共 {{ myTags.length }} 个</span>
        </div>
        <AppEmpty v-if="myTags.length === 0" text="还没有标签" icon="🏷️" />
        <div v-else class="mt-3 flex flex-wrap gap-2">
          <el-tag v-for="tag in myTags" :key="tag.id" closable effect="plain" @close="onDelete(tag.id)">
            {{ tag.name }}
          </el-tag>
        </div>
      </AppCard>

      <AppCard>
        <div class="section-row">
          <h3 class="text-headline font-bold text-ink">推荐标签</h3>
          <span class="text-meta text-ink-3">点击添加</span>
        </div>
        <div class="mt-3 flex flex-wrap gap-2">
          <el-button
            v-for="item in templates"
            :key="item.id"
            type="primary"
            plain
            size="small"
            @click="onAddFromTemplate(item)"
          >
            ＋ {{ item.name }}
          </el-button>
        </div>
      </AppCard>
    </template>

    <!-- 新建标签弹窗 -->
    <el-dialog :model-value="creating" title="新建标签" width="420px" @update:model-value="creating = $event">
      <div class="field">
        <label>标签名</label>
        <el-input v-model="newName" :maxlength="12" placeholder="如：旅行" />
      </div>
      <template #footer>
        <el-button plain @click="creating = false">取消</el-button>
        <el-button type="primary" @click="onCreate">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>
