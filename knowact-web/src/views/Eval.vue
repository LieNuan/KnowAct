<template>
  <div>
    <div class="page-card">
      <div class="flex-row" style="justify-content: space-between">
        <div class="flex-row">
          <span style="font-weight: 600">评测数据集</span>
          <el-select v-model="selectedDatasetId" style="width: 320px" placeholder="请选择数据集" @change="onDatasetChange">
            <el-option v-for="d in datasets" :key="d.id" :label="`${d.name}（${d.kbId} 号知识库）`" :value="d.id" />
          </el-select>
          <el-tag v-if="selectedDataset" effect="plain" type="info">{{ selectedDataset.description }}</el-tag>
        </div>
        <span class="flex-row">
          <el-button type="primary" size="small" @click="openDatasetDialog">新建数据集</el-button>
          <el-button type="danger" plain size="small" :disabled="!selectedDataset" @click="removeDataset">删除当前数据集</el-button>
        </span>
      </div>
    </div>

    <div class="page-card">
      <el-tabs v-model="activeTab">
        <el-tab-pane :label="`题目管理（${qas.length}）`" name="qas">
          <div class="flex-row mb12" style="justify-content: space-between">
            <span class="muted">每道题需标注「标准答案所在文档名」用于计算 Recall@K / 命中率，可另填关键词计算关键词命中率</span>
            <el-button type="primary" size="small" :disabled="!selectedDatasetId" @click="openAddQa">添加题目</el-button>
          </div>
          <el-table :data="qas" size="small" max-height="440" empty-text="暂无题目，请先选择数据集或添加题目">
            <el-table-column prop="id" label="ID" width="56" />
            <el-table-column prop="question" label="问题" min-width="230" />
            <el-table-column prop="expectedAnswer" label="标准答案" min-width="220" show-overflow-tooltip />
            <el-table-column label="标准文档" min-width="170">
              <template #default="{ row }">
                <el-tag v-for="d in parseList(row.expectedDocNames)" :key="d" size="small" effect="plain" style="margin: 2px">{{ d }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="关键词" min-width="150">
              <template #default="{ row }">
                <el-tag v-for="k in parseList(row.expectedKeywords)" :key="k" size="small" type="warning" effect="plain" style="margin: 2px">{{ k }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="110">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="openEditQa(row)">编辑</el-button>
                <el-button link type="danger" size="small" @click="removeQa(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <el-tab-pane label="运行评测与对比" name="runs">
          <div class="page-card" style="box-shadow: none; border: 1px solid #eef1f6; background: #fafbfe">
            <div class="card-title"><span>新建评测运行</span><span class="sub">使用指定「分块策略 + Embedding 模型」在内存中重建索引并逐题检索，不影响线上已入库切片</span></div>
            <el-form :model="runForm" label-width="100px" size="small">
              <el-row :gutter="12">
                <el-col :span="8">
                  <el-form-item label="Embedding 模型">
                    <el-select v-model="runForm.embeddingModel" style="width: 100%">
                      <el-option v-for="m in options.embeddingModels" :key="m.name" :label="m.name" :value="m.name" />
                    </el-select>
                  </el-form-item>
                </el-col>
                <el-col :span="8">
                  <el-form-item label="分块策略">
                    <el-select v-model="runForm.chunkStrategy" style="width: 100%">
                      <el-option v-for="s in options.strategies" :key="s.code" :label="s.label" :value="s.code" />
                    </el-select>
                  </el-form-item>
                </el-col>
                <el-col :span="8">
                  <el-form-item label="检索模式">
                    <el-select v-model="runForm.mode" style="width: 100%">
                      <el-option label="混合检索（向量 + 关键词）" value="hybrid" />
                      <el-option label="仅向量检索" value="vector" />
                      <el-option label="仅关键词检索（BM25）" value="keyword" />
                    </el-select>
                  </el-form-item>
                </el-col>
                <el-col :span="8">
                  <el-form-item label="分块大小">
                    <el-input-number v-model="runForm.chunkSize" :min="50" :max="4000" :step="50" style="width: 100%" />
                  </el-form-item>
                </el-col>
                <el-col :span="8">
                  <el-form-item label="分块重叠">
                    <el-input-number v-model="runForm.chunkOverlap" :min="0" :max="1000" :step="10" style="width: 100%" />
                  </el-form-item>
                </el-col>
                <el-col :span="8">
                  <el-form-item label="TopK">
                    <el-input-number v-model="runForm.topK" :min="1" :max="20" style="width: 100%" />
                  </el-form-item>
                </el-col>
                <el-col :span="8">
                  <el-form-item label="向量权重">
                    <el-input-number v-model="runForm.vectorWeight" :min="0" :max="1" :step="0.1" :precision="2" style="width: 100%" />
                  </el-form-item>
                </el-col>
                <el-col :span="10">
                  <el-form-item label="运行名称">
                    <el-input v-model="runForm.name" placeholder="可选，默认按模型+策略自动生成" />
                  </el-form-item>
                </el-col>
                <el-col :span="6">
                  <el-form-item label-width="10px">
                    <el-button type="primary" :loading="running" :disabled="!selectedDatasetId || !qas.length" @click="startRun">开始评测</el-button>
                  </el-form-item>
                </el-col>
              </el-row>
            </el-form>
          </div>

          <div class="card-title" style="margin-top: 14px">
            <span>评测运行记录</span>
            <el-button size="small" @click="loadRuns">刷新</el-button>
          </div>
          <el-table :data="runs" size="small" v-loading="loadingRuns" @selection-change="onRunSelection" empty-text="暂无评测记录">
            <el-table-column type="selection" width="42" />
            <el-table-column prop="id" label="ID" width="50" />
            <el-table-column prop="name" label="名称" min-width="200" show-overflow-tooltip />
            <el-table-column prop="embeddingModel" label="模型" width="130" />
            <el-table-column label="策略/大小" width="130">
              <template #default="{ row }">{{ row.chunkStrategy }} {{ row.chunkSize }}/{{ row.chunkOverlap }}</template>
            </el-table-column>
            <el-table-column label="TopK/模式" width="110">
              <template #default="{ row }">{{ row.topK }} · {{ row.mode }}</template>
            </el-table-column>
            <el-table-column prop="chunkCount" label="切片" width="60" />
            <el-table-column label="Recall@K" width="94">
              <template #default="{ row }"><b>{{ pct(row.recallAtK) }}</b></template>
            </el-table-column>
            <el-table-column label="命中率@1" width="90">
              <template #default="{ row }">{{ pct(row.hitRate) }}</template>
            </el-table-column>
            <el-table-column label="MRR" width="76">
              <template #default="{ row }">{{ pct(row.mrr) }}</template>
            </el-table-column>
            <el-table-column label="关键词命中" width="94">
              <template #default="{ row }">{{ pct(row.keywordHitRate) }}</template>
            </el-table-column>
            <el-table-column prop="avgLatencyMs" label="平均耗时" width="86">
              <template #default="{ row }">{{ row.avgLatencyMs }}ms</template>
            </el-table-column>
            <el-table-column label="状态" width="76">
              <template #default="{ row }">
                <el-tag size="small" :type="row.status === 'DONE' ? 'success' : (row.status === 'FAILED' ? 'danger' : 'warning')">{{ row.status }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="110">
              <template #default="{ row }">
                <el-button link type="primary" size="small" :disabled="row.status !== 'DONE'" @click="openRunDetail(row)">详情</el-button>
                <el-button link type="danger" size="small" @click="removeRun(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>

          <div class="card-title" style="margin-top: 16px">
            <span>勾选运行记录进行指标对比</span>
            <span class="sub">未勾选时默认展示最近 8 次完成的评测</span>
          </div>
          <div ref="compareRef" class="chart-box" style="height: 300px"></div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 数据集弹窗 -->
    <el-dialog v-model="datasetDialog.visible" title="新建评测数据集" width="480px">
      <el-form label-width="88px">
        <el-form-item label="名称">
          <el-input v-model="datasetDialog.form.name" placeholder="例如：产品与课程知识库 QA 评测集" />
        </el-form-item>
        <el-form-item label="关联知识库">
          <el-select v-model="datasetDialog.form.kbId" style="width: 100%">
            <el-option v-for="kb in kbs" :key="kb.id" :label="kb.name" :value="kb.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述">
          <el-input v-model="datasetDialog.form.description" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="datasetDialog.visible = false">取消</el-button>
        <el-button type="primary" @click="saveDataset">创建</el-button>
      </template>
    </el-dialog>

    <!-- QA 弹窗 -->
    <el-dialog v-model="qaDialog.visible" :title="qaDialog.isEdit ? '编辑题目' : '添加题目'" width="620px">
      <el-form label-width="110px">
        <el-form-item label="问题">
          <el-input v-model="qaDialog.form.question" placeholder="用户会怎么问？" />
        </el-form-item>
        <el-form-item label="标准答案">
          <el-input v-model="qaDialog.form.expectedAnswer" type="textarea" :rows="2" placeholder="可选，用于展示对照" />
        </el-form-item>
        <el-form-item label="标准文档名">
          <el-input v-model="qaDialog.form.docNamesText" placeholder="多个用逗号或换行分隔，如：售后服务政策.md, 订单与物流说明.md" />
        </el-form-item>
        <el-form-item label="答案关键词">
          <el-input v-model="qaDialog.form.keywordsText" placeholder="多个用逗号或换行分隔，如：7天, 自然日, 无理由" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="qaDialog.visible = false">取消</el-button>
        <el-button type="primary" @click="saveQa">保存</el-button>
      </template>
    </el-dialog>

    <!-- 评测详情抽屉 -->
    <el-drawer v-model="runDrawer.visible" :title="`评测详情 · ${runDrawer.run?.name || ''}`" size="56%">
      <template v-if="runDrawer.run">
        <div class="flex-row mb12">
          <el-tag effect="plain">样本数 {{ runDrawer.run.qaCount }}</el-tag>
          <el-tag effect="plain" type="info">切片数 {{ runDrawer.run.chunkCount }}</el-tag>
          <el-tag effect="plain" type="success">Recall@{{ runDrawer.run.topK }} {{ pct(runDrawer.run.recallAtK) }}</el-tag>
          <el-tag effect="plain" type="success">命中率@1 {{ pct(runDrawer.run.hitRate) }}</el-tag>
          <el-tag effect="plain" type="warning">MRR {{ pct(runDrawer.run.mrr) }}</el-tag>
          <el-tag effect="plain" type="warning">关键词命中 {{ pct(runDrawer.run.keywordHitRate) }}</el-tag>
          <el-tag effect="plain" type="info">平均耗时 {{ runDrawer.run.avgLatencyMs }} ms</el-tag>
        </div>
        <div class="muted mb12">{{ runDrawer.run.embeddingModel }} · {{ runDrawer.run.chunkStrategy }} {{ runDrawer.run.chunkSize }}/{{ runDrawer.run.chunkOverlap }} · 模式 {{ runDrawer.run.mode }} · TopK {{ runDrawer.run.topK }}</div>
        <el-collapse v-if="runDrawer.detail?.questions?.length" v-model="runDrawer.openQuestion">
          <el-collapse-item v-for="q in runDrawer.detail.questions" :key="q.qaId" :name="q.qaId">
            <template #title>
              <span class="flex-row" style="gap: 6px">
                <el-tag size="small" :type="q.hitAt1 ? 'success' : 'danger'">{{ q.hitAt1 ? '命中@1' : (q.recallHit ? `召回@${q.firstRank}` : '未召回') }}</el-tag>
                <span>{{ q.question }}</span>
              </span>
            </template>
            <div class="muted" style="margin-bottom: 6px">
              标准文档：{{ (q.expectedDocNames || []).join('、') || '-' }} ｜ 关键词：{{ (q.expectedKeywords || []).join('、') || '-' }} ｜ 首次命中排名：{{ q.firstRank || '-' }} ｜ 耗时：{{ q.latencyMs }}ms
            </div>
            <el-table :data="q.results" size="small" border>
              <el-table-column prop="rank" label="#" width="42" />
              <el-table-column prop="docName" label="文档" width="150" show-overflow-tooltip />
              <el-table-column prop="score" label="综合" width="70">
                <template #default="{ row }">{{ Number(row.score).toFixed(3) }}</template>
              </el-table-column>
              <el-table-column prop="vectorScore" label="向量" width="70">
                <template #default="{ row }">{{ Number(row.vectorScore).toFixed(3) }}</template>
              </el-table-column>
              <el-table-column prop="keywordScore" label="关键词" width="70">
                <template #default="{ row }">{{ Number(row.keywordScore).toFixed(3) }}</template>
              </el-table-column>
              <el-table-column label="相关" width="66">
                <template #default="{ row }">
                  <el-tag size="small" :type="row.relevant ? 'success' : 'info'">{{ row.relevant ? '相关' : '不相关' }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="preview" label="片段预览" min-width="220" show-overflow-tooltip />
            </el-table>
          </el-collapse-item>
        </el-collapse>
        <div v-else class="empty-tip">暂无逐题明细</div>
      </template>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import * as echarts from 'echarts'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../api/http'

const datasets = ref([])
const kbs = ref([])
const selectedDatasetId = ref(null)
const qas = ref([])
const runs = ref([])
const options = ref({ embeddingModels: [], strategies: [], defaults: {} })
const activeTab = ref('qas')
const running = ref(false)
const loadingRuns = ref(false)
const compareRef = ref()
let compareChart = null
let selectedRuns = []

const runForm = reactive({
  embeddingModel: 'text-embedding-v3',
  chunkStrategy: 'recursive',
  chunkSize: 500,
  chunkOverlap: 80,
  topK: 5,
  mode: 'hybrid',
  vectorWeight: 0.6,
  name: ''
})
const datasetDialog = reactive({ visible: false, form: { name: '', kbId: null, description: '' } })
const qaDialog = reactive({
  visible: false,
  isEdit: false,
  editId: null,
  form: { question: '', expectedAnswer: '', docNamesText: '', keywordsText: '' }
})
const runDrawer = reactive({ visible: false, run: null, detail: null, openQuestion: [] })

const selectedDataset = computed(() => datasets.value.find((d) => d.id === selectedDatasetId.value))

function pct(v) {
  if (v === null || v === undefined || Number.isNaN(Number(v))) return '-'
  return (Number(v) * 100).toFixed(1) + '%'
}
function parseList(json) {
  if (!json) return []
  try {
    const v = JSON.parse(json)
    return Array.isArray(v) ? v : []
  } catch (e) {
    return []
  }
}
function splitInput(text) {
  return (text || '')
    .split(/[,，\n]/)
    .map((s) => s.trim())
    .filter(Boolean)
}

async function loadDatasets() {
  datasets.value = (await http.get('/eval/datasets')) || []
  if (!selectedDatasetId.value && datasets.value.length) {
    selectedDatasetId.value = datasets.value[0].id
  }
  if (selectedDatasetId.value && !datasets.value.some((d) => d.id === selectedDatasetId.value)) {
    selectedDatasetId.value = datasets.value[0]?.id || null
  }
}
async function loadKbs() {
  kbs.value = (await http.get('/knowledge/bases')) || []
}
async function loadOptions() {
  options.value = (await http.get('/eval/options')) || { embeddingModels: [], strategies: [], defaults: {} }
  const d = options.value.defaults || {}
  runForm.embeddingModel = options.value.embeddingModels?.[0]?.name || d.embeddingModel || 'text-embedding-v3'
  runForm.chunkStrategy = d.chunkStrategy || 'recursive'
  runForm.chunkSize = d.chunkSize || 500
  runForm.chunkOverlap = d.chunkOverlap || 80
  runForm.topK = d.topK || 5
  runForm.mode = d.mode || 'hybrid'
  runForm.vectorWeight = d.vectorWeight ?? 0.6
}
async function loadQas() {
  if (!selectedDatasetId.value) {
    qas.value = []
    return
  }
  qas.value = (await http.get(`/eval/datasets/${selectedDatasetId.value}/qas`)) || []
}
async function loadRuns() {
  loadingRuns.value = true
  try {
    runs.value = (await http.get('/eval/runs', { params: { datasetId: selectedDatasetId.value || undefined } })) || []
    selectedRuns = []
    await nextTick()
    renderCompareChart()
  } finally {
    loadingRuns.value = false
  }
}
async function onDatasetChange() {
  await Promise.all([loadQas(), loadRuns()])
}

function openDatasetDialog() {
  datasetDialog.form = { name: '', kbId: kbs.value[0]?.id || null, description: '' }
  datasetDialog.visible = true
}
async function saveDataset() {
  if (!datasetDialog.form.name.trim()) {
    ElMessage.warning('请填写数据集名称')
    return
  }
  const ds = await http.post('/eval/datasets', datasetDialog.form)
  datasetDialog.visible = false
  ElMessage.success('数据集已创建')
  selectedDatasetId.value = ds.id
  await loadDatasets()
  await loadQas()
  await loadRuns()
}
async function removeDataset() {
  if (!selectedDataset) return
  try {
    await ElMessageBox.confirm(`确认删除数据集「${selectedDataset.name}」及其题目？`, '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  await http.delete(`/eval/datasets/${selectedDataset.id}`)
  ElMessage.success('已删除')
  selectedDatasetId.value = null
  await loadDatasets()
  await loadQas()
  await loadRuns()
}

function openAddQa() {
  qaDialog.isEdit = false
  qaDialog.editId = null
  qaDialog.form = { question: '', expectedAnswer: '', docNamesText: '', keywordsText: '' }
  qaDialog.visible = true
}
function openEditQa(row) {
  qaDialog.isEdit = true
  qaDialog.editId = row.id
  qaDialog.form = {
    question: row.question,
    expectedAnswer: row.expectedAnswer || '',
    docNamesText: parseList(row.expectedDocNames).join(', '),
    keywordsText: parseList(row.expectedKeywords).join(', ')
  }
  qaDialog.visible = true
}
async function saveQa() {
  if (!qaDialog.form.question.trim()) {
    ElMessage.warning('请填写问题')
    return
  }
  const payload = {
    datasetId: selectedDatasetId.value,
    question: qaDialog.form.question,
    expectedAnswer: qaDialog.form.expectedAnswer,
    expectedDocNames: splitInput(qaDialog.form.docNamesText),
    expectedKeywords: splitInput(qaDialog.form.keywordsText)
  }
  if (qaDialog.isEdit) {
    await http.put(`/eval/qas/${qaDialog.editId}`, payload)
    ElMessage.success('题目已更新')
  } else {
    await http.post('/eval/qas', payload)
    ElMessage.success('题目已添加')
  }
  qaDialog.visible = false
  await loadQas()
}
async function removeQa(row) {
  try {
    await ElMessageBox.confirm('确认删除该题目？', '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  await http.delete(`/eval/qas/${row.id}`)
  ElMessage.success('已删除')
  await loadQas()
}

async function startRun() {
  if (!selectedDataset.value) return
  running.value = true
  try {
    const run = await http.post('/eval/runs', {
      datasetId: selectedDatasetId.value,
      kbId: selectedDataset.value.kbId,
      embeddingModel: runForm.embeddingModel,
      chunkStrategy: runForm.chunkStrategy,
      chunkSize: runForm.chunkSize,
      chunkOverlap: runForm.chunkOverlap,
      topK: runForm.topK,
      mode: runForm.mode,
      vectorWeight: runForm.vectorWeight,
      name: runForm.name || undefined
    })
    ElMessage.success(`评测完成：Recall@${run.topK} ${pct(run.recallAtK)}，命中率@1 ${pct(run.hitRate)}，MRR ${pct(run.mrr)}`)
    await loadRuns()
  } finally {
    running.value = false
  }
}
function onRunSelection(selection) {
  selectedRuns = selection || []
  renderCompareChart()
}
async function removeRun(row) {
  try {
    await ElMessageBox.confirm(`确认删除评测记录「${row.name}」？`, '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  await http.delete(`/eval/runs/${row.id}`)
  ElMessage.success('已删除')
  await loadRuns()
}
async function openRunDetail(row) {
  const run = await http.get(`/eval/runs/${row.id}`)
  let detail = null
  try {
    detail = run.detail ? JSON.parse(run.detail) : null
  } catch (e) {
    detail = null
  }
  runDrawer.run = run
  runDrawer.detail = detail
  runDrawer.openQuestion = []
  runDrawer.visible = true
}

function renderCompareChart() {
  if (!compareRef.value) return
  if (!compareChart) {
    compareChart = echarts.init(compareRef.value)
  }
  let list = selectedRuns.length ? selectedRuns : runs.value.filter((r) => r.status === 'DONE').slice(0, 8).slice().reverse()
  if (!list.length) {
    compareChart.clear()
    return
  }
  const labels = list.map((r) => `#${r.id} ${r.name?.slice(0, 16) || ''}`)
  const metricSeries = (name, key, color) => ({
    name,
    type: 'bar',
    barMaxWidth: 26,
    data: list.map((r) => +((r[key] || 0) * 100).toFixed(1)),
    itemStyle: { borderRadius: [4, 4, 0, 0], color },
    label: { show: true, position: 'top', formatter: (p) => p.value + '%', fontSize: 10 }
  })
  compareChart.setOption(
    {
      tooltip: { trigger: 'axis', valueFormatter: (v) => v + '%' },
      legend: { top: 0 },
      grid: { left: 46, right: 18, top: 38, bottom: 62 },
      xAxis: { type: 'category', data: labels, axisLabel: { interval: 0, rotate: 20, width: 120, overflow: 'truncate' } },
      yAxis: { type: 'value', max: 100, axisLabel: { formatter: '{value}%' } },
      series: [
        metricSeries('Recall@K', 'recallAtK', '#3f7bff'),
        metricSeries('命中率@1', 'hitRate', '#36c88a'),
        metricSeries('MRR', 'mrr', '#f5a623'),
        metricSeries('关键词命中率', 'keywordHitRate', '#9254de')
      ]
    },
    true
  )
}

watch(activeTab, async (tab) => {
  if (tab === 'runs') {
    await nextTick()
    renderCompareChart()
    compareChart && compareChart.resize()
  }
})

function onResize() {
  compareChart && compareChart.resize()
}

onMounted(async () => {
  window.addEventListener('resize', onResize)
  try {
    await Promise.all([loadDatasets(), loadKbs(), loadOptions()])
    await Promise.all([loadQas(), loadRuns()])
  } catch (e) {
    // ignore
  }
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  compareChart && compareChart.dispose()
})
</script>
