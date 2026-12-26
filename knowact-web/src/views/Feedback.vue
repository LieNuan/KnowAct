<template>
  <div class="page-card">
    <el-tabs v-model="activeTab">
      <el-tab-pane label="用户反馈（赞 / 踩 + 纠错）" name="feedback">
        <div class="flex-row mb12" style="justify-content: space-between">
          <span class="flex-row">
            <el-select v-model="fbType" placeholder="全部类型" clearable size="small" style="width: 110px" @change="onFbSearch">
              <el-option label="赞" value="UP" />
              <el-option label="踩" value="DOWN" />
            </el-select>
            <el-select v-model="fbStatus" placeholder="全部状态" clearable size="small" style="width: 120px" @change="onFbSearch">
              <el-option label="待处理" value="NEW" />
              <el-option label="已沉淀" value="PROMOTED" />
              <el-option label="已忽略" value="IGNORED" />
            </el-select>
            <el-button size="small" @click="loadFeedback">刷新</el-button>
          </span>
          <span class="muted">闭环流程：用户踩 + 纠错标注 → 沉淀为待补充问答 → 审核通过后写入知识库（向量化入库）</span>
        </div>
        <el-table :data="feedbacks" size="small" v-loading="loadingFb" empty-text="暂无反馈，可在「智能问答」中对回答点赞或踩">
          <el-table-column prop="id" label="ID" width="52" />
          <el-table-column label="类型" width="66">
            <template #default="{ row }">
              <el-tag size="small" :type="row.type === 'UP' ? 'success' : 'danger'">{{ row.type === 'UP' ? '赞' : '踩' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="username" label="用户" width="88" />
          <el-table-column prop="question" label="用户问题" min-width="170" show-overflow-tooltip />
          <el-table-column prop="answer" label="原回答" min-width="180" show-overflow-tooltip />
          <el-table-column prop="reason" label="原因" width="110" show-overflow-tooltip />
          <el-table-column prop="comment" label="补充说明" width="130" show-overflow-tooltip />
          <el-table-column prop="correctedAnswer" label="纠错标注" min-width="180" show-overflow-tooltip />
          <el-table-column label="状态" width="84">
            <template #default="{ row }">
              <el-tag size="small" :type="fbStatusType(row.status)">{{ fbStatusText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="140">
            <template #default="{ row }">
              <el-button link type="primary" size="small" :disabled="row.status !== 'NEW'" @click="openPromote(row)">沉淀为问答</el-button>
              <el-button link type="info" size="small" :disabled="row.status !== 'NEW'" @click="ignore(row)">忽略</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div style="margin-top: 12px; display: flex; justify-content: flex-end">
          <el-pagination background layout="total, prev, pager, next" :total="fbTotal" :page-size="fbSize" :current-page="fbPage" @current-change="onFbPage" />
        </div>
      </el-tab-pane>

      <el-tab-pane :label="`待补充问答（${pqTotal}）`" name="pending">
        <div class="flex-row mb12" style="justify-content: space-between">
          <span class="flex-row">
            <el-select v-model="pqStatus" placeholder="全部状态" clearable size="small" style="width: 120px" @change="onPqSearch">
              <el-option label="待审核" value="PENDING" />
              <el-option label="已入库" value="CONVERTED" />
              <el-option label="已驳回" value="REJECTED" />
            </el-select>
            <el-button size="small" @click="loadPending">刷新</el-button>
          </span>
          <span class="muted">审核通过后会在目标知识库生成 QA 文档并完成切片向量化，立即可被 RAG 检索</span>
        </div>
        <el-table :data="pending" size="small" v-loading="loadingPq" empty-text="暂无待补充问答">
          <el-table-column prop="id" label="ID" width="52" />
          <el-table-column prop="question" label="问题" min-width="200" />
          <el-table-column prop="answer" label="答案" min-width="260" show-overflow-tooltip />
          <el-table-column label="目标知识库" width="140">
            <template #default="{ row }">{{ kbName(row.kbId) }}</template>
          </el-table-column>
          <el-table-column label="状态" width="86">
            <template #default="{ row }">
              <el-tag size="small" :type="row.status === 'CONVERTED' ? 'success' : (row.status === 'REJECTED' ? 'info' : 'warning')">{{ pqStatusText(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="convertedDocId" label="入库文档ID" width="94">
            <template #default="{ row }">{{ row.convertedDocId || '-' }}</template>
          </el-table-column>
          <el-table-column label="操作" width="190">
            <template #default="{ row }">
              <el-button link type="primary" size="small" :disabled="row.status === 'CONVERTED'" @click="openEditPending(row)">编辑</el-button>
              <el-button link type="success" size="small" :disabled="row.status !== 'PENDING'" @click="openApprove(row)">通过并入知识库</el-button>
              <el-button link type="danger" size="small" :disabled="row.status !== 'PENDING'" @click="reject(row)">驳回</el-button>
            </template>
          </el-table-column>
        </el-table>
        <div style="margin-top: 12px; display: flex; justify-content: flex-end">
          <el-pagination background layout="total, prev, pager, next" :total="pqTotal" :page-size="pqSize" :current-page="pqPage" @current-change="onPqPage" />
        </div>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="promoteDialog.visible" title="沉淀为待补充问答" width="480px">
      <el-form label-width="90px">
        <el-form-item label="用户问题">
          <div class="pre-wrap">{{ promoteDialog.feedback?.question }}</div>
        </el-form-item>
        <el-form-item label="纠错后的答案">
          <div class="pre-wrap" style="max-height: 140px; overflow-y: auto">{{ promoteAnswer(promoteDialog.feedback) }}</div>
        </el-form-item>
        <el-form-item label="暂存知识库">
          <el-select v-model="promoteDialog.kbId" placeholder="可选，审核入库时也可再选择" clearable style="width: 100%">
            <el-option v-for="kb in kbs" :key="kb.id" :label="kb.name" :value="kb.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="promoteDialog.visible = false">取消</el-button>
        <el-button type="primary" @click="doPromote">确认沉淀</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editDialog.visible" title="编辑待补充问答" width="560px">
      <el-form label-width="90px">
        <el-form-item label="问题">
          <el-input v-model="editDialog.form.question" />
        </el-form-item>
        <el-form-item label="答案">
          <el-input v-model="editDialog.form.answer" type="textarea" :rows="4" />
        </el-form-item>
        <el-form-item label="目标知识库">
          <el-select v-model="editDialog.form.kbId" clearable style="width: 100%">
            <el-option v-for="kb in kbs" :key="kb.id" :label="kb.name" :value="kb.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDialog.visible = false">取消</el-button>
        <el-button type="primary" @click="savePending">保存</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="approveDialog.visible" title="审核通过并写入知识库" width="460px">
      <el-form label-width="90px">
        <el-form-item label="问题">
          <div class="pre-wrap">{{ approveDialog.item?.question }}</div>
        </el-form-item>
        <el-form-item label="答案">
          <div class="pre-wrap" style="max-height: 140px; overflow-y: auto">{{ approveDialog.item?.answer }}</div>
        </el-form-item>
        <el-form-item label="写入知识库">
          <el-select v-model="approveDialog.kbId" placeholder="请选择目标知识库" style="width: 100%">
            <el-option v-for="kb in kbs" :key="kb.id" :label="kb.name" :value="kb.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="approveDialog.visible = false">取消</el-button>
        <el-button type="primary" :disabled="!approveDialog.kbId" @click="doApprove">通过并入库</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../api/http'

const activeTab = ref('feedback')
const kbs = ref([])
const feedbacks = ref([])
const fbTotal = ref(0)
const fbPage = ref(1)
const fbSize = 10
const fbType = ref('')
const fbStatus = ref('')
const loadingFb = ref(false)

const pending = ref([])
const pqTotal = ref(0)
const pqPage = ref(1)
const pqSize = 10
const pqStatus = ref('')
const loadingPq = ref(false)

const promoteDialog = reactive({ visible: false, feedback: null, kbId: null })
const editDialog = reactive({ visible: false, id: null, form: { question: '', answer: '', kbId: null } })
const approveDialog = reactive({ visible: false, item: null, kbId: null })

function fbStatusText(s) {
  return { NEW: '待处理', PROMOTED: '已沉淀', IGNORED: '已忽略' }[s] || s
}
function fbStatusType(s) {
  if (s === 'PROMOTED') return 'success'
  if (s === 'IGNORED') return 'info'
  return 'warning'
}
function pqStatusText(s) {
  return { PENDING: '待审核', CONVERTED: '已入库', REJECTED: '已驳回' }[s] || s
}
function kbName(id) {
  return kbs.value.find((k) => k.id === id)?.name || (id ? `#${id}` : '-')
}
function promoteAnswer(f) {
  if (!f) return ''
  return f.correctedAnswer || f.comment || f.answer || ''
}

async function loadKbs() {
  kbs.value = (await http.get('/knowledge/bases')) || []
}
async function loadFeedback() {
  loadingFb.value = true
  try {
    const data = await http.get('/eval/feedback', {
      params: { page: fbPage.value, size: fbSize, type: fbType.value || undefined, status: fbStatus.value || undefined }
    })
    feedbacks.value = data?.list || []
    fbTotal.value = data?.total || 0
  } finally {
    loadingFb.value = false
  }
}
function onFbSearch() {
  fbPage.value = 1
  loadFeedback()
}
function onFbPage(p) {
  fbPage.value = p
  loadFeedback()
}
async function loadPending() {
  loadingPq.value = true
  try {
    const data = await http.get('/eval/pending-qas', {
      params: { page: pqPage.value, size: pqSize, status: pqStatus.value || undefined }
    })
    pending.value = data?.list || []
    pqTotal.value = data?.total || 0
  } finally {
    loadingPq.value = false
  }
}
function onPqSearch() {
  pqPage.value = 1
  loadPending()
}
function onPqPage(p) {
  pqPage.value = p
  loadPending()
}

function openPromote(row) {
  promoteDialog.feedback = row
  promoteDialog.kbId = kbs.value[0]?.id || null
  promoteDialog.visible = true
}
async function doPromote() {
  await http.post(`/eval/feedback/${promoteDialog.feedback.id}/promote`, { kbId: promoteDialog.kbId || undefined })
  promoteDialog.visible = false
  ElMessage.success('已沉淀为待补充问答，请到「待补充问答」审核入库')
  await Promise.all([loadFeedback(), loadPending()])
}
async function ignore(row) {
  await http.post(`/eval/feedback/${row.id}/ignore`)
  ElMessage.success('已忽略')
  await loadFeedback()
}

function openEditPending(row) {
  editDialog.id = row.id
  editDialog.form = { question: row.question, answer: row.answer, kbId: row.kbId }
  editDialog.visible = true
}
async function savePending() {
  await http.put(`/eval/pending-qas/${editDialog.id}`, editDialog.form)
  editDialog.visible = false
  ElMessage.success('已保存')
  await loadPending()
}
function openApprove(row) {
  approveDialog.item = row
  approveDialog.kbId = row.kbId || kbs.value[0]?.id || null
  approveDialog.visible = true
}
async function doApprove() {
  const data = await http.post(`/eval/pending-qas/${approveDialog.item.id}/approve`, { kbId: approveDialog.kbId })
  approveDialog.visible = false
  ElMessage.success(`已写入知识库：${data.docName}（${data.chunkCount} 个切片）`)
  await Promise.all([loadPending(), loadFeedback()])
}
async function reject(row) {
  await http.post(`/eval/pending-qas/${row.id}/reject`)
  ElMessage.success('已驳回')
  await loadPending()
}

onMounted(async () => {
  try {
    await loadKbs()
    await Promise.all([loadFeedback(), loadPending()])
  } catch (e) {
    // ignore
  }
})
</script>
