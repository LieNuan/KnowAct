<template>
  <div>
    <div class="stat-grid">
      <div class="stat-card" v-for="s in statusList" :key="s.code">
        <div class="stat-label">{{ s.label }}</div>
        <div class="stat-value">{{ stats[s.code] ?? 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">工单总数</div>
        <div class="stat-value">{{ stats.total ?? 0 }}</div>
      </div>
    </div>

    <div class="page-card">
      <div class="card-title">
        <span>人工工单（状态机：待分配 → 已分配 → 处理中 → 待回访 → 已关闭）</span>
        <span class="flex-row">
          <el-select v-model="statusFilter" placeholder="全部状态" clearable size="small" style="width: 130px" @change="onSearch">
            <el-option v-for="s in statusList" :key="s.code" :label="s.label" :value="s.code" />
          </el-select>
          <el-input v-model="keyword" placeholder="工单号 / 主题" size="small" style="width: 180px" clearable @keyup.enter="onSearch" />
          <el-button size="small" type="primary" @click="onSearch">查询</el-button>
        </span>
      </div>
      <el-table :data="tickets" size="small" v-loading="loading" empty-text="暂无工单">
        <el-table-column prop="ticketNo" label="工单号" width="180">
          <template #default="{ row }"><span class="mono">{{ row.ticketNo }}</span></template>
        </el-table-column>
        <el-table-column prop="subject" label="主题" min-width="200" show-overflow-tooltip />
        <el-table-column prop="username" label="提交人" width="90" />
        <el-table-column label="来源" width="110">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="row.source === 'AI_FALLBACK' ? 'danger' : (row.source === 'AGENT_TOOL' ? 'warning' : 'info')">
              {{ sourceText(row.source) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="优先级" width="86">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="row.priority === 'HIGH' ? 'danger' : (row.priority === 'LOW' ? 'info' : 'warning')">{{ row.priority }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag size="small" :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="assigneeName" label="处理人" width="96">
          <template #default="{ row }">{{ row.assigneeName || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="220">
          <template #default="{ row }">
            <el-button v-if="row.status === 'CREATED'" link type="primary" size="small" @click="openAssign(row)">分配</el-button>
            <el-button v-if="row.status === 'ASSIGNED'" link type="primary" size="small" @click="doStart(row)">开始处理</el-button>
            <el-button v-if="row.status === 'PROCESSING'" link type="success" size="small" @click="openResolve(row)">处理完成</el-button>
            <el-button v-if="row.status === 'RESOLVED'" link type="warning" size="small" @click="openFollow(row)">回访</el-button>
            <el-button link type="info" size="small" @click="openDetail(row.id)">详情</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div style="margin-top: 12px; display: flex; justify-content: flex-end">
        <el-pagination
          background
          layout="total, prev, pager, next"
          :total="total"
          :page-size="size"
          :current-page="page"
          @current-change="onPage"
        />
      </div>
    </div>

    <el-drawer v-model="drawer.visible" :title="`工单详情 · ${drawer.ticket?.ticketNo || ''}`" size="46%">
      <div v-if="drawer.ticket">
        <el-descriptions :column="2" border size="small">
          <el-descriptions-item label="主题" :span="2">{{ drawer.ticket.subject }}</el-descriptions-item>
          <el-descriptions-item label="状态">
            <el-tag size="small" :type="statusType(drawer.ticket.status)">{{ statusText(drawer.ticket.status) }}</el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="来源">{{ sourceText(drawer.ticket.source) }}</el-descriptions-item>
          <el-descriptions-item label="提交人">{{ drawer.ticket.username }}</el-descriptions-item>
          <el-descriptions-item label="处理人">{{ drawer.ticket.assigneeName || '-' }}</el-descriptions-item>
          <el-descriptions-item label="优先级">{{ drawer.ticket.priority }}</el-descriptions-item>
          <el-descriptions-item label="创建时间">{{ fmtTime(drawer.ticket.createdAt) }}</el-descriptions-item>
          <el-descriptions-item label="问题描述" :span="2">
            <div class="pre-wrap">{{ drawer.ticket.description || '-' }}</div>
          </el-descriptions-item>
          <el-descriptions-item v-if="drawer.ticket.resolution" label="处理结果" :span="2">
            <div class="pre-wrap">{{ drawer.ticket.resolution }}</div>
          </el-descriptions-item>
          <el-descriptions-item v-if="drawer.ticket.followUpRemark" label="回访记录" :span="2">
            <div class="pre-wrap">{{ drawer.ticket.followUpRemark }}（{{ drawer.ticket.satisfied ? '满意' : '不满意' }}）</div>
          </el-descriptions-item>
        </el-descriptions>

        <div class="card-title" style="margin-top: 18px">流转日志</div>
        <el-timeline>
          <el-timeline-item v-for="log in drawer.logs" :key="log.id" :timestamp="fmtTime(log.createdAt)" placement="top">
            <b>{{ actionText(log.action) }}</b>
            <span class="muted" style="margin-left: 8px">{{ log.fromStatus ? statusText(log.fromStatus) : '—' }} → {{ statusText(log.toStatus) }}</span>
            <div class="muted">操作人：{{ log.operatorName || '-' }}</div>
            <div v-if="log.remark" class="pre-wrap" style="font-size: 13px; margin-top: 2px">{{ log.remark }}</div>
          </el-timeline-item>
        </el-timeline>
      </div>
    </el-drawer>

    <el-dialog v-model="assignDialog.visible" title="分配工单" width="440px">
      <el-form label-width="80px">
        <el-form-item label="工单">{{ assignDialog.ticket?.ticketNo }}</el-form-item>
        <el-form-item label="处理人">
          <el-select v-model="assignDialog.assigneeId" placeholder="选择客服 / 管理员" style="width: 100%">
            <el-option v-for="u in agents" :key="u.id" :label="`${u.nickname || u.username}（${roleText(u.role)}）`" :value="u.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignDialog.visible = false">取消</el-button>
        <el-button type="primary" :disabled="!assignDialog.assigneeId" @click="doAssign">确认分配</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="resolveDialog.visible" title="处理完成" width="480px">
      <el-form label-width="80px">
        <el-form-item label="工单">{{ resolveDialog.ticket?.ticketNo }}</el-form-item>
        <el-form-item label="处理结果">
          <el-input v-model="resolveDialog.resolution" type="textarea" :rows="4" placeholder="填写处理结果，提交后状态变为「待回访」" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resolveDialog.visible = false">取消</el-button>
        <el-button type="primary" :disabled="!resolveDialog.resolution.trim()" @click="doResolve">提交</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="followDialog.visible" title="工单回访" width="480px">
      <el-form label-width="80px">
        <el-form-item label="工单">{{ followDialog.ticket?.ticketNo }}</el-form-item>
        <el-form-item label="回访结果">
          <el-radio-group v-model="followDialog.satisfied">
            <el-radio :value="true">满意（关闭工单）</el-radio>
            <el-radio :value="false">不满意（退回重新处理）</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="回访备注">
          <el-input v-model="followDialog.remark" type="textarea" :rows="3" placeholder="记录回访沟通情况" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="followDialog.visible = false">取消</el-button>
        <el-button type="primary" @click="doFollow">提交回访</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../api/http'

const statusList = [
  { code: 'CREATED', label: '待分配' },
  { code: 'ASSIGNED', label: '已分配' },
  { code: 'PROCESSING', label: '处理中' },
  { code: 'RESOLVED', label: '待回访' },
  { code: 'CLOSED', label: '已关闭' }
]
const STATUS_TEXT = Object.fromEntries(statusList.map((s) => [s.code, s.label]))
const ACTION_TEXT = { CREATE: '创建工单', ASSIGN: '分配', START: '开始处理', RESOLVE: '处理完成', FOLLOW_UP: '回访' }
const SOURCE_TEXT = { AI_FALLBACK: 'AI低置信', USER_MANUAL: '用户转人工', AGENT_TOOL: 'AI工具建单' }

const stats = ref({})
const tickets = ref([])
const users = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const statusFilter = ref('')
const keyword = ref('')
const loading = ref(false)

const drawer = reactive({ visible: false, ticket: null, logs: [] })
const assignDialog = reactive({ visible: false, ticket: null, assigneeId: null })
const resolveDialog = reactive({ visible: false, ticket: null, resolution: '' })
const followDialog = reactive({ visible: false, ticket: null, satisfied: true, remark: '' })

const agents = computed(() => users.value.filter((u) => u.role !== 'USER'))

function statusText(s) {
  return STATUS_TEXT[s] || s
}
function statusType(s) {
  if (s === 'CREATED') return 'warning'
  if (s === 'ASSIGNED') return ''
  if (s === 'PROCESSING') return 'primary'
  if (s === 'RESOLVED') return 'success'
  return 'info'
}
function sourceText(s) {
  return SOURCE_TEXT[s] || s
}
function actionText(a) {
  return ACTION_TEXT[a] || a
}
function roleText(r) {
  return { ADMIN: '管理员', AGENT: '客服', USER: '用户' }[r] || r
}
function fmtTime(t) {
  return t ? String(t).replace('T', ' ').slice(0, 19) : ''
}

async function loadStats() {
  stats.value = (await http.get('/ticket/stats')) || {}
}
async function loadTickets() {
  loading.value = true
  try {
    const data = await http.get('/ticket/list', {
      params: { page: page.value, size, status: statusFilter.value || undefined, keyword: keyword.value || undefined }
    })
    tickets.value = data?.list || []
    total.value = data?.total || 0
  } finally {
    loading.value = false
  }
}
async function loadUsers() {
  users.value = (await http.get('/auth/users')) || []
}
function onSearch() {
  page.value = 1
  loadTickets()
}
function onPage(p) {
  page.value = p
  loadTickets()
}
async function refreshAll() {
  await Promise.all([loadTickets(), loadStats()])
  if (drawer.visible && drawer.ticket) {
    await openDetail(drawer.ticket.id, true)
  }
}

async function openDetail(id, silent = false) {
  if (!silent) drawer.visible = true
  const data = await http.get(`/ticket/${id}`)
  drawer.ticket = data.ticket
  drawer.logs = data.logs || []
}

function openAssign(t) {
  assignDialog.ticket = t
  assignDialog.assigneeId = agents.value[0]?.id || null
  assignDialog.visible = true
}
async function doAssign() {
  const agent = users.value.find((u) => u.id === assignDialog.assigneeId)
  await http.post(`/ticket/${assignDialog.ticket.id}/assign`, {
    assigneeId: assignDialog.assigneeId,
    assigneeName: agent ? agent.nickname || agent.username : undefined
  })
  assignDialog.visible = false
  ElMessage.success('分配成功，状态变为「已分配」')
  await refreshAll()
}
async function doStart(t) {
  await http.post(`/ticket/${t.id}/start`)
  ElMessage.success('已开始处理')
  await refreshAll()
}
function openResolve(t) {
  resolveDialog.ticket = t
  resolveDialog.resolution = ''
  resolveDialog.visible = true
}
async function doResolve() {
  await http.post(`/ticket/${resolveDialog.ticket.id}/resolve`, { resolution: resolveDialog.resolution })
  resolveDialog.visible = false
  ElMessage.success('处理完成，进入待回访')
  await refreshAll()
}
function openFollow(t) {
  followDialog.ticket = t
  followDialog.satisfied = true
  followDialog.remark = ''
  followDialog.visible = true
}
async function doFollow() {
  await http.post(`/ticket/${followDialog.ticket.id}/follow-up`, {
    satisfied: followDialog.satisfied,
    remark: followDialog.remark
  })
  followDialog.visible = false
  ElMessage.success(followDialog.satisfied ? '回访满意，工单已关闭' : '回访不满意，工单已退回重新处理')
  await refreshAll()
}

onMounted(async () => {
  try {
    await Promise.all([loadStats(), loadTickets(), loadUsers()])
  } catch (e) {
    // ignore
  }
})
</script>
