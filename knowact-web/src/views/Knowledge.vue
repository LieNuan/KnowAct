<template>
  <div>
    <el-row :gutter="14">
      <el-col :span="8">
        <div class="page-card" style="min-height: 560px">
          <div class="card-title">
            <span>知识库（多租户空间）</span>
            <el-button type="primary" size="small" @click="openCreateKb">新建知识库</el-button>
          </div>
          <div v-if="!bases.length" class="empty-tip">暂无知识库</div>
          <div
            v-for="kb in bases"
            :key="kb.id"
            class="kb-item"
            :class="{ active: kb.id === currentKbId }"
            @click="selectKb(kb)"
          >
            <div class="flex-row" style="justify-content: space-between">
              <b>{{ kb.name }}</b>
              <span class="flex-row" style="gap: 4px">
                <el-button link type="primary" size="small" @click.stop="openEditKb(kb)">编辑</el-button>
                <el-button link type="danger" size="small" @click.stop="deleteKb(kb)">删除</el-button>
              </span>
            </div>
            <div class="muted" style="margin: 4px 0">{{ kb.description || '暂无描述' }}</div>
            <div class="flex-row" style="gap: 6px">
              <el-tag size="small" effect="plain">{{ kb.embeddingModel }}</el-tag>
              <el-tag size="small" effect="plain" type="info">{{ strategyLabel(kb.chunkStrategy) }} {{ kb.chunkSize }}/{{ kb.chunkOverlap }}</el-tag>
              <el-tag size="small" effect="plain" type="success">{{ kb.docCount }} 文档 / {{ kb.chunkCount }} 切片</el-tag>
            </div>
          </div>
        </div>
      </el-col>

      <el-col :span="16">
        <div class="page-card" style="min-height: 560px">
          <div class="card-title">
            <span>{{ currentKb ? currentKb.name + ' · 文档列表' : '文档列表' }}</span>
            <span class="flex-row" v-if="currentKb">
              <el-upload
                :http-request="doUpload"
                :show-file-list="false"
                accept=".pdf,.docx,.md,.txt,.markdown"
              >
                <el-button type="primary" size="small">上传 PDF / Word / Markdown</el-button>
              </el-upload>
              <el-button size="small" @click="openTextDialog">新建文本 / QA 文档</el-button>
              <el-button size="small" :loading="loadingDocs" @click="loadDocs">刷新</el-button>
            </span>
          </div>
          <el-table :data="docs" v-loading="loadingDocs" size="small" empty-text="暂无文档，点击右上角上传">
            <el-table-column prop="id" label="ID" width="56" />
            <el-table-column prop="name" label="文档名称" min-width="170" show-overflow-tooltip />
            <el-table-column prop="fileType" label="类型" width="76">
              <template #default="{ row }">
                <el-tag size="small" effect="plain">{{ row.fileType }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="120">
              <template #default="{ row }">
                <el-tooltip :disabled="!row.errorMsg" :content="row.errorMsg || ''" placement="top">
                  <el-tag size="small" :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
                </el-tooltip>
              </template>
            </el-table-column>
            <el-table-column prop="charCount" label="字符数" width="78" />
            <el-table-column prop="chunkCount" label="切片数" width="70" />
            <el-table-column label="操作" width="220">
              <template #default="{ row }">
                <el-button link type="primary" size="small" :disabled="row.status !== 'DONE'" @click="openChunks(row)">切片预览</el-button>
                <el-button link type="warning" size="small" @click="reindex(row)">重建索引</el-button>
                <el-button link type="danger" size="small" @click="deleteDoc(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="muted" style="margin-top: 10px">
            流水线：上传 → 解析（PDFBox / POI / 文本）→ 切片（{{ strategyLabel(currentKb?.chunkStrategy) }}）→ 向量化（{{ currentKb?.embeddingModel }}）→ 落库，处理中状态会自动轮询刷新
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 知识库编辑 -->
    <el-dialog v-model="kbDialog.visible" :title="kbDialog.isEdit ? '编辑知识库' : '新建知识库'" width="520px">
      <el-form :model="kbDialog.form" label-width="110px">
        <el-form-item label="名称">
          <el-input v-model="kbDialog.form.name" placeholder="例如：产品与课程知识库" />
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="kbDialog.form.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="Embedding 模型">
          <el-select v-model="kbDialog.form.embeddingModel" style="width: 100%">
            <el-option v-for="m in embeddingModels" :key="m.name" :label="`${m.name}（${m.description}）`" :value="m.name" />
          </el-select>
        </el-form-item>
        <el-form-item label="默认分块策略">
          <el-select v-model="kbDialog.form.chunkStrategy" style="width: 100%">
            <el-option v-for="s in strategies" :key="s.code" :label="s.label" :value="s.code" />
          </el-select>
        </el-form-item>
        <el-form-item label="分块大小">
          <el-input-number v-model="kbDialog.form.chunkSize" :min="50" :max="4000" :step="50" />
          <span class="muted" style="margin-left: 8px">字符</span>
        </el-form-item>
        <el-form-item label="重叠大小">
          <el-input-number v-model="kbDialog.form.chunkOverlap" :min="0" :max="1000" :step="10" />
          <span class="muted" style="margin-left: 8px">字符（需小于分块大小）</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="kbDialog.visible = false">取消</el-button>
        <el-button type="primary" @click="saveKb">保存</el-button>
      </template>
    </el-dialog>

    <!-- 新建文本文档 -->
    <el-dialog v-model="textDialog.visible" title="新建文本 / QA 文档" width="620px">
      <el-form :model="textDialog.form" label-width="80px">
        <el-form-item label="文档名">
          <el-input v-model="textDialog.form.name" placeholder="例如：退换货补充说明.md" />
        </el-form-item>
        <el-form-item label="内容">
          <el-input v-model="textDialog.form.content" type="textarea" :rows="10" placeholder="支持 Markdown 文本；QA 沉淀文档建议格式：问题：...\n答案：..." />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="textDialog.visible = false">取消</el-button>
        <el-button type="primary" :disabled="!textDialog.form.content.trim()" @click="saveTextDoc">提交并入库</el-button>
      </template>
    </el-dialog>

    <!-- 切片预览 -->
    <el-dialog v-model="chunkDialog.visible" :title="`切片预览 · ${chunkDialog.doc?.name || ''}`" width="900px">
      <el-tabs v-model="chunkDialog.tab">
        <el-tab-pane label="模拟切片预览（调参对比）" name="preview">
          <div class="flex-row mb12">
            <span class="muted">分块策略</span>
            <el-select v-model="chunkDialog.preview.strategy" style="width: 150px" size="small">
              <el-option v-for="s in strategies" :key="s.code" :label="s.label" :value="s.code" />
            </el-select>
            <span class="muted">分块大小</span>
            <el-input-number v-model="chunkDialog.preview.chunkSize" :min="50" :max="4000" :step="50" size="small" style="width: 130px" />
            <span class="muted">重叠</span>
            <el-input-number v-model="chunkDialog.preview.chunkOverlap" :min="0" :max="1000" :step="10" size="small" style="width: 120px" />
            <el-button type="primary" size="small" :loading="chunkDialog.loading" @click="runPreview">开始预览</el-button>
          </div>
          <div v-if="chunkDialog.previewResult" class="mb12">
            <el-tag type="success" effect="plain" style="margin-right: 8px">
              共 {{ chunkDialog.previewResult.chunkCount }} 片 · 平均 {{ chunkDialog.previewResult.avgChars }} 字 · 最大 {{ chunkDialog.previewResult.maxChars }} · 最小 {{ chunkDialog.previewResult.minChars }} · 总字数 {{ chunkDialog.previewResult.totalChars }}
            </el-tag>
          </div>
          <div v-if="chunkDialog.previewResult" style="max-height: 460px; overflow-y: auto">
            <div v-for="c in chunkDialog.previewResult.chunks" :key="c.index" class="cite-item">
              <div class="cite-head"><b>#{{ c.index + 1 }}</b><span class="muted">{{ c.charCount }} 字</span></div>
              <div class="cite-body" style="max-height: none">{{ c.content }}</div>
            </div>
          </div>
          <div v-else class="empty-tip">选择策略与参数后点击「开始预览」，不会影响已入库切片</div>
        </el-tab-pane>
        <el-tab-pane :label="`已入库切片（${chunkDialog.savedChunks.length}）`" name="saved">
          <div v-if="chunkDialog.savedDoc" class="mb12">
            <el-tag effect="plain" style="margin-right: 8px">状态：{{ statusText(chunkDialog.savedDoc.status) }}</el-tag>
            <el-tag effect="plain" type="info" style="margin-right: 8px">字符数：{{ chunkDialog.savedDoc.charCount }}</el-tag>
            <el-tag effect="plain" type="success">切片数：{{ chunkDialog.savedDoc.chunkCount }}</el-tag>
          </div>
          <div v-if="!chunkDialog.savedChunks.length" class="empty-tip">暂无已入库切片</div>
          <div style="max-height: 460px; overflow-y: auto">
            <div v-for="c in chunkDialog.savedChunks" :key="c.id" class="cite-item">
              <div class="cite-head">
                <b>#{{ c.chunkIndex + 1 }}</b>
                <span class="muted">{{ c.charCount }} 字</span>
                <el-tag size="small" effect="plain" type="info">{{ c.embeddingModel }} · {{ c.dim }} 维</el-tag>
              </div>
              <div class="cite-body" style="max-height: none">{{ c.content }}</div>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../api/http'

const bases = ref([])
const currentKbId = ref(null)
const docs = ref([])
const embeddingModels = ref([])
const loadingDocs = ref(false)
let pollTimer = null

const strategies = [
  { code: 'recursive', label: '递归分隔符' },
  { code: 'sentence', label: '按句分段' },
  { code: 'fixed', label: '固定长度' },
  { code: 'qa', label: 'QA 问答对' }
]
const STATUS_TEXT = { PENDING: '排队中', PARSING: '解析中', CHUNKING: '切片中', EMBEDDING: '向量化中', DONE: '已完成', FAILED: '失败' }

const currentKb = computed(() => bases.value.find((k) => k.id === currentKbId.value))

const kbDialog = reactive({
  visible: false,
  isEdit: false,
  editId: null,
  form: { name: '', description: '', embeddingModel: 'text-embedding-v3', chunkStrategy: 'recursive', chunkSize: 500, chunkOverlap: 80 }
})
const textDialog = reactive({ visible: false, form: { name: '', content: '' } })
const chunkDialog = reactive({
  visible: false,
  doc: null,
  savedDoc: null,
  tab: 'saved',
  savedChunks: [],
  loading: false,
  preview: { strategy: 'recursive', chunkSize: 500, chunkOverlap: 80 },
  previewResult: null
})

function strategyLabel(code) {
  return strategies.find((s) => s.code === code)?.label || code || '-'
}
function statusText(s) {
  return STATUS_TEXT[s] || s
}
function statusType(s) {
  if (s === 'DONE') return 'success'
  if (s === 'FAILED') return 'danger'
  return 'warning'
}

async function loadBases() {
  bases.value = (await http.get('/knowledge/bases')) || []
  if (!currentKbId.value && bases.value.length) {
    currentKbId.value = bases.value[0].id
    await loadDocs()
  } else if (currentKbId.value && !bases.value.some((b) => b.id === currentKbId.value)) {
    currentKbId.value = bases.value[0]?.id || null
    await loadDocs()
  }
}
async function loadModels() {
  embeddingModels.value = (await http.get('/knowledge/embedding-models')) || []
}
async function loadDocs() {
  if (!currentKbId.value) {
    docs.value = []
    return
  }
  loadingDocs.value = true
  try {
    docs.value = (await http.get(`/knowledge/bases/${currentKbId.value}/documents`)) || []
    schedulePoll()
  } finally {
    loadingDocs.value = false
  }
}
function schedulePoll() {
  clearTimeout(pollTimer)
  const processing = docs.value.some((d) => ['PENDING', 'PARSING', 'CHUNKING', 'EMBEDDING'].includes(d.status))
  if (processing) {
    pollTimer = setTimeout(async () => {
      try {
        docs.value = (await http.get(`/knowledge/bases/${currentKbId.value}/documents`)) || []
        bases.value = (await http.get('/knowledge/bases')) || []
        schedulePoll()
      } catch (e) {
        // ignore
      }
    }, 1500)
  }
}
async function selectKb(kb) {
  currentKbId.value = kb.id
  await loadDocs()
}

function openCreateKb() {
  kbDialog.isEdit = false
  kbDialog.editId = null
  kbDialog.form = {
    name: '',
    description: '',
    embeddingModel: embeddingModels.value[0]?.name || 'text-embedding-v3',
    chunkStrategy: 'recursive',
    chunkSize: 500,
    chunkOverlap: 80
  }
  kbDialog.visible = true
}
function openEditKb(kb) {
  kbDialog.isEdit = true
  kbDialog.editId = kb.id
  kbDialog.form = {
    name: kb.name,
    description: kb.description,
    embeddingModel: kb.embeddingModel,
    chunkStrategy: kb.chunkStrategy,
    chunkSize: kb.chunkSize,
    chunkOverlap: kb.chunkOverlap
  }
  kbDialog.visible = true
}
async function saveKb() {
  if (!kbDialog.form.name.trim()) {
    ElMessage.warning('请填写知识库名称')
    return
  }
  if (kbDialog.isEdit) {
    await http.put(`/knowledge/bases/${kbDialog.editId}`, kbDialog.form)
    ElMessage.success('知识库已更新')
  } else {
    const kb = await http.post('/knowledge/bases', kbDialog.form)
    ElMessage.success('知识库已创建')
    if (kb?.id) currentKbId.value = kb.id
  }
  kbDialog.visible = false
  await loadBases()
  await loadDocs()
}
async function deleteKb(kb) {
  try {
    await ElMessageBox.confirm(`确认删除知识库「${kb.name}」及其下所有文档与切片？`, '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  await http.delete(`/knowledge/bases/${kb.id}`)
  ElMessage.success('已删除')
  if (currentKbId.value === kb.id) currentKbId.value = null
  await loadBases()
}

async function doUpload({ file }) {
  if (!currentKbId.value) return
  const form = new FormData()
  form.append('file', file)
  await http.post(`/knowledge/bases/${currentKbId.value}/documents`, form, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
  ElMessage.success(`已上传「${file.name}」，正在解析切片`)
  await loadDocs()
  await loadBases()
}
function openTextDialog() {
  textDialog.form = { name: '', content: '' }
  textDialog.visible = true
}
async function saveTextDoc() {
  if (!currentKbId.value) return
  await http.post(`/knowledge/bases/${currentKbId.value}/documents/text`, {
    name: textDialog.form.name || undefined,
    content: textDialog.form.content
  })
  textDialog.visible = false
  ElMessage.success('文本已提交，正在入库')
  await loadDocs()
  await loadBases()
}
async function reindex(doc) {
  await http.post(`/knowledge/documents/${doc.id}/reindex`)
  ElMessage.success('已触发重建索引')
  await loadDocs()
}
async function deleteDoc(doc) {
  try {
    await ElMessageBox.confirm(`确认删除文档「${doc.name}」及其切片？`, '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  await http.delete(`/knowledge/documents/${doc.id}`)
  ElMessage.success('已删除')
  await loadDocs()
  await loadBases()
}

async function openChunks(doc) {
  chunkDialog.doc = doc
  chunkDialog.savedDoc = doc
  chunkDialog.tab = 'saved'
  chunkDialog.visible = true
  chunkDialog.preview = {
    strategy: currentKb.value?.chunkStrategy || 'recursive',
    chunkSize: currentKb.value?.chunkSize || 500,
    chunkOverlap: currentKb.value?.chunkOverlap || 80
  }
  chunkDialog.previewResult = null
  chunkDialog.savedChunks = []
  const data = await http.get(`/knowledge/documents/${doc.id}/chunks`)
  chunkDialog.savedDoc = data.doc
  chunkDialog.savedChunks = data.chunks || []
}
async function runPreview() {
  if (!chunkDialog.doc) return
  chunkDialog.loading = true
  try {
    chunkDialog.previewResult = await http.post('/knowledge/chunk-preview', {
      docId: chunkDialog.doc.id,
      strategy: chunkDialog.preview.strategy,
      chunkSize: chunkDialog.preview.chunkSize,
      chunkOverlap: chunkDialog.preview.chunkOverlap
    })
  } finally {
    chunkDialog.loading = false
  }
}

onMounted(async () => {
  try {
    await loadModels()
    await loadBases()
    await loadDocs()
  } catch (e) {
    // ignore
  }
})
onBeforeUnmount(() => clearTimeout(pollTimer))
</script>

<style scoped>
.kb-item {
  border: 1px solid #e8edf5;
  border-radius: 9px;
  padding: 10px 12px;
  margin-bottom: 10px;
  cursor: pointer;
  transition: all 0.15s;
}
.kb-item:hover {
  border-color: #b7d0ff;
  background: #f7faff;
}
.kb-item.active {
  border-color: #3f7bff;
  background: #f0f6ff;
}
</style>
