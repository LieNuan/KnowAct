<template>
  <div>
    <div class="stat-grid">
      <div class="stat-card">
        <div class="stat-label">会话总数</div>
        <div class="stat-value">{{ stats.sessionCount ?? 0 }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">消息总数</div>
        <div class="stat-value">{{ stats.messageCount ?? 0 }}</div>
        <div class="stat-hint">今日 {{ stats.todayMessages ?? 0 }} 条</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">平均置信度</div>
        <div class="stat-value">{{ fmtPct(stats.avgConfidence) }}</div>
        <div class="stat-hint">阈值 {{ stats.confidenceThreshold ?? '-' }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">低置信回答</div>
        <div class="stat-value" style="color: #f56c6c">{{ stats.lowConfidenceCount ?? 0 }}</div>
        <div class="stat-hint">会自动生成人工工单</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">工具调用次数</div>
        <div class="stat-value">{{ stats.toolCallCount ?? 0 }}</div>
        <div class="stat-hint">今日 {{ stats.todayToolCalls ?? 0 }} 次</div>
      </div>
    </div>

    <div class="page-card">
      <div class="card-title">
        <span>会话监控</span>
        <span class="flex-row">
          <el-input v-model="keyword" placeholder="搜索标题 / 用户名" size="small" style="width: 200px" clearable @keyup.enter="onSearch" />
          <el-button size="small" type="primary" @click="onSearch">查询</el-button>
        </span>
      </div>
      <el-table :data="sessions" size="small" v-loading="loading" empty-text="暂无会话">
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="title" label="会话标题" min-width="220" show-overflow-tooltip />
        <el-table-column prop="username" label="用户" width="100" />
        <el-table-column prop="messageCount" label="消息数" width="80" />
        <el-table-column label="最近置信度" width="110">
          <template #default="{ row }">
            <el-tag v-if="row.lastConfidence !== null && row.lastConfidence !== undefined" size="small" :type="confType(row.lastConfidence)">
              {{ Number(row.lastConfidence).toFixed(3) }}
            </el-tag>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="更新时间" width="160">
          <template #default="{ row }">{{ fmtTime(row.updatedAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="140">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="openDetail(row.id)">查看对话</el-button>
            <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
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

    <el-drawer v-model="drawer.visible" :title="`会话详情 · ${drawer.session?.title || ''}`" size="52%">
      <div v-if="drawer.session" class="flex-row mb12">
        <el-tag effect="plain">用户：{{ drawer.session.username }}</el-tag>
        <el-tag effect="plain" type="info">消息数：{{ drawer.session.messageCount }}</el-tag>
        <el-tag effect="plain" type="success">创建：{{ fmtTime(drawer.session.createdAt) }}</el-tag>
      </div>
      <div v-loading="drawer.loading">
        <div v-for="m in drawer.messages" :key="m.id" class="msg-row" :class="m.role === 'USER' ? 'user' : 'assistant'">
          <div class="msg-bubble" style="max-width: 94%">
            <div v-if="m.role === 'USER'" class="pre-wrap">{{ m.content }}</div>
            <template v-else>
              <div class="pre-wrap">{{ m.content }}</div>
              <div v-if="m.toolCalls && m.toolCalls.length" style="margin-top: 8px">
                <el-tooltip v-for="(t, ti) in m.toolCalls" :key="ti" placement="top" :content="`参数：${t.arguments}\n结果：${t.result}`">
                  <el-tag :type="t.success ? 'success' : 'danger'" size="small" effect="plain" style="margin-right: 6px">
                    {{ t.toolKey }} · {{ t.durationMs }} ms
                  </el-tag>
                </el-tooltip>
              </div>
              <div v-if="m.citations && m.citations.length" style="margin-top: 8px">
                <el-collapse>
                  <el-collapse-item :title="`引用来源（${m.citations.length} 条）`" name="c">
                    <div v-for="c in m.citations" :key="c.index" class="cite-item" :class="{ used: c.used }">
                      <div class="cite-head">
                        <b>[{{ c.index }}] {{ c.docName }}</b>
                        <el-tag size="small" effect="plain">综合 {{ Number(c.score).toFixed(3) }}</el-tag>
                        <el-tag v-if="c.used" size="small" type="success" effect="plain">已引用</el-tag>
                      </div>
                      <div class="cite-body">{{ c.content }}</div>
                    </div>
                  </el-collapse-item>
                </el-collapse>
              </div>
              <div class="msg-meta">
                <el-tag v-if="m.confidence !== null && m.confidence !== undefined" size="small" :type="confType(m.confidence)">
                  置信度 {{ Number(m.confidence).toFixed(3) }}
                </el-tag>
                <el-tag v-if="m.latencyMs" size="small" type="info" effect="plain">{{ m.latencyMs }} ms</el-tag>
                <el-tag v-if="m.needHuman" size="small" type="danger">低置信转人工</el-tag>
                <el-tag v-if="m.ticketNo" size="small" type="warning">工单 {{ m.ticketNo }}</el-tag>
                <span class="muted">#{{ m.id }} · {{ fmtTime(m.createdAt) }}</span>
              </div>
            </template>
          </div>
        </div>
        <div v-if="!drawer.messages.length && !drawer.loading" class="empty-tip">该会话暂无消息</div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../api/http'

const stats = ref({})
const sessions = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const keyword = ref('')
const loading = ref(false)
const drawer = reactive({ visible: false, session: null, messages: [], loading: false })

function fmtPct(v) {
  if (v === null || v === undefined) return '-'
  return (Number(v) * 100).toFixed(1) + '%'
}
function confType(v) {
  if (v >= 0.6) return 'success'
  if (v >= 0.45) return 'warning'
  return 'danger'
}
function fmtTime(t) {
  return t ? String(t).replace('T', ' ').slice(0, 19) : ''
}

async function loadStats() {
  stats.value = (await http.get('/ai/stats')) || {}
}
async function loadSessions() {
  loading.value = true
  try {
    const data = await http.get('/ai/sessions', { params: { page: page.value, size, keyword: keyword.value || undefined } })
    sessions.value = data?.list || []
    total.value = data?.total || 0
  } finally {
    loading.value = false
  }
}
function onSearch() {
  page.value = 1
  loadSessions()
}
function onPage(p) {
  page.value = p
  loadSessions()
}
async function openDetail(id) {
  drawer.visible = true
  drawer.loading = true
  drawer.messages = []
  drawer.session = null
  try {
    const data = await http.get(`/ai/sessions/${id}`)
    drawer.session = data.session
    drawer.messages = data.messages || []
  } finally {
    drawer.loading = false
  }
}
async function remove(row) {
  try {
    await ElMessageBox.confirm(`确认删除会话「${row.title}」及其消息记录？`, '提示', { type: 'warning' })
  } catch (e) {
    return
  }
  await http.delete(`/ai/sessions/${row.id}`)
  ElMessage.success('已删除')
  await Promise.all([loadSessions(), loadStats()])
}

onMounted(async () => {
  try {
    await Promise.all([loadStats(), loadSessions()])
  } catch (e) {
    // ignore
  }
})
</script>
