<template>
  <div>
    <div class="stat-grid">
      <div class="stat-card">
        <div class="stat-label">评测题目数</div>
        <div class="stat-value">{{ summary.qaCount ?? '-' }}</div>
        <div class="stat-hint">数据集 {{ summary.datasetCount ?? 0 }} 个</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">评测运行次数</div>
        <div class="stat-value">{{ summary.runCount ?? '-' }}</div>
        <div class="stat-hint">对比不同分块策略 / Embedding 模型</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">最佳 Recall@K</div>
        <div class="stat-value">{{ pct(summary.bestRecall) }}</div>
        <div class="stat-hint">平均 Recall@K {{ pct(summary.avgRecall) }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">AI 会话 / 消息</div>
        <div class="stat-value">{{ aiStats.sessionCount ?? 0 }} / {{ aiStats.messageCount ?? 0 }}</div>
        <div class="stat-hint">今日消息 {{ aiStats.todayMessages ?? 0 }} 条</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">平均置信度</div>
        <div class="stat-value">{{ pct(aiStats.avgConfidence) }}</div>
        <div class="stat-hint">低置信 {{ aiStats.lowConfidenceCount ?? 0 }} 条（阈值 {{ aiStats.confidenceThreshold ?? '-' }}）</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">反馈 赞 / 踩</div>
        <div class="stat-value">{{ summary.feedbackUp ?? 0 }} / {{ summary.feedbackDown ?? 0 }}</div>
        <div class="stat-hint">工具调用 {{ aiStats.toolCallCount ?? 0 }} 次</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">待补充问答</div>
        <div class="stat-value">{{ summary.pendingQaCount ?? 0 }}</div>
        <div class="stat-hint">已沉淀入库 {{ summary.convertedQaCount ?? 0 }} 条</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">人工工单</div>
        <div class="stat-value">{{ ticketStats.total ?? 0 }}</div>
        <div class="stat-hint">待分配 {{ ticketStats.CREATED ?? 0 }} · 处理中 {{ (ticketStats.ASSIGNED ?? 0) + (ticketStats.PROCESSING ?? 0) }}</div>
      </div>
    </div>

    <div class="page-card">
      <div class="card-title">
        <span>最近评测指标对比</span>
        <span class="sub">Recall@K / 命中率@1 / MRR / 关键词命中率（%）</span>
      </div>
      <div ref="metricRef" class="chart-box"></div>
    </div>

    <el-row :gutter="14">
      <el-col :span="12">
        <div class="page-card">
          <div class="card-title"><span>Embedding 模型对比</span><span class="sub">按模型聚合平均指标</span></div>
          <div ref="modelRef" class="chart-box" style="height: 280px"></div>
        </div>
      </el-col>
      <el-col :span="12">
        <div class="page-card">
          <div class="card-title"><span>分块策略对比</span><span class="sub">按策略 + 分块大小聚合</span></div>
          <div ref="strategyRef" class="chart-box" style="height: 280px"></div>
        </div>
      </el-col>
    </el-row>

    <el-row :gutter="14">
      <el-col :span="15">
        <div class="page-card">
          <div class="card-title"><span>用户反馈趋势</span><span class="sub">最近 14 天赞 / 踩数量</span></div>
          <div ref="feedbackRef" class="chart-box" style="height: 270px"></div>
        </div>
      </el-col>
      <el-col :span="9">
        <div class="page-card">
          <div class="card-title"><span>待补充问答状态</span></div>
          <div ref="pendingRef" class="chart-box" style="height: 270px"></div>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import * as echarts from 'echarts'
import http from '../api/http'

const summary = ref({})
const aiStats = ref({})
const ticketStats = ref({})
const metricRef = ref()
const modelRef = ref()
const strategyRef = ref()
const feedbackRef = ref()
const pendingRef = ref()
const charts = reactive({})

function pct(v) {
  if (v === null || v === undefined || Number.isNaN(Number(v))) return '-'
  return (Number(v) * 100).toFixed(1) + '%'
}

const STATUS_TEXT = { PENDING: '待审核', CONVERTED: '已入库', REJECTED: '已驳回' }

function initChart(key, el) {
  if (!el) return null
  const chart = echarts.init(el)
  charts[key] = chart
  return chart
}

function setOption(key, option) {
  if (charts[key]) charts[key].setOption(option, true)
}

function barOption(labels, series) {
  return {
    tooltip: { trigger: 'axis', valueFormatter: (v) => (v === null || v === undefined ? '-' : v + '%') },
    legend: { top: 0 },
    grid: { left: 46, right: 18, top: 38, bottom: 58 },
    xAxis: { type: 'category', data: labels, axisLabel: { interval: 0, rotate: labels.length > 5 ? 24 : 0, width: 110, overflow: 'truncate' } },
    yAxis: { type: 'value', max: 100, axisLabel: { formatter: '{value}%' } },
    series: series.map((s) => ({
      name: s.name,
      type: 'bar',
      barMaxWidth: 26,
      data: s.data,
      itemStyle: { borderRadius: [4, 4, 0, 0], color: s.color },
      label: { show: true, position: 'top', formatter: (p) => (p.value === null ? '' : p.value + '%'), fontSize: 10 }
    }))
  }
}

function renderCharts(data) {
  const runs = data.runs || []
  setOption(
    'metric',
    barOption(
      runs.map((r) => `#${r.id} ${r.embeddingModel}/${r.chunkStrategy}(${r.chunkSize})`),
      [
        { name: 'Recall@K', data: runs.map((r) => +(r.recallAtK * 100).toFixed(1)), color: '#3f7bff' },
        { name: '命中率@1', data: runs.map((r) => +(r.hitRate * 100).toFixed(1)), color: '#36c88a' },
        { name: 'MRR', data: runs.map((r) => +(r.mrr * 100).toFixed(1)), color: '#f5a623' },
        { name: '关键词命中率', data: runs.map((r) => +(r.keywordHitRate * 100).toFixed(1)), color: '#9254de' }
      ]
    )
  )
  const modelCmp = data.modelCompare || []
  setOption(
    'model',
    barOption(modelCmp.map((m) => m.label), [
      { name: 'Recall@K', data: modelCmp.map((m) => +(m.recallAtK * 100).toFixed(1)), color: '#3f7bff' },
      { name: '命中率@1', data: modelCmp.map((m) => +(m.hitRate * 100).toFixed(1)), color: '#36c88a' },
      { name: 'MRR', data: modelCmp.map((m) => +(m.mrr * 100).toFixed(1)), color: '#f5a623' }
    ])
  )
  const strategyCmp = data.strategyCompare || []
  setOption(
    'strategy',
    barOption(strategyCmp.map((m) => m.label), [
      { name: 'Recall@K', data: strategyCmp.map((m) => +(m.recallAtK * 100).toFixed(1)), color: '#3f7bff' },
      { name: '命中率@1', data: strategyCmp.map((m) => +(m.hitRate * 100).toFixed(1)), color: '#36c88a' },
      { name: 'MRR', data: strategyCmp.map((m) => +(m.mrr * 100).toFixed(1)), color: '#f5a623' }
    ])
  )
  const trend = data.feedbackTrend || []
  setOption('feedback', {
    tooltip: { trigger: 'axis' },
    legend: { top: 0, data: ['赞', '踩'] },
    grid: { left: 40, right: 20, top: 36, bottom: 40 },
    xAxis: { type: 'category', data: trend.map((t) => t.date.slice(5)), boundaryGap: false },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      { name: '赞', type: 'line', smooth: true, data: trend.map((t) => t.up), itemStyle: { color: '#36c88a' }, areaStyle: { opacity: 0.12 } },
      { name: '踩', type: 'line', smooth: true, data: trend.map((t) => t.down), itemStyle: { color: '#f56c6c' }, areaStyle: { opacity: 0.12 } }
    ]
  })
  const pending = data.pendingStatus || []
  setOption('pending', {
    tooltip: { trigger: 'item', formatter: '{b}: {c} ({d}%)' },
    legend: { bottom: 0 },
    series: [
      {
        type: 'pie',
        radius: ['42%', '68%'],
        center: ['50%', '45%'],
        data: pending.map((p) => ({ name: STATUS_TEXT[p.status] || p.status, value: p.count })),
        label: { formatter: '{b}\n{c}' }
      }
    ]
  })
}

async function load() {
  const [dash, ai, ticket] = await Promise.all([
    http.get('/eval/dashboard?days=14'),
    http.get('/ai/stats'),
    http.get('/ticket/stats')
  ])
  summary.value = dash.summary || {}
  aiStats.value = ai || {}
  ticketStats.value = ticket || {}
  renderCharts(dash)
}

function onResize() {
  Object.values(charts).forEach((c) => c && c.resize())
}

onMounted(async () => {
  initChart('metric', metricRef.value)
  initChart('model', modelRef.value)
  initChart('strategy', strategyRef.value)
  initChart('feedback', feedbackRef.value)
  initChart('pending', pendingRef.value)
  window.addEventListener('resize', onResize)
  try {
    await load()
  } catch (e) {
    // 错误已由拦截器提示
  }
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  Object.values(charts).forEach((c) => c && c.dispose())
})
</script>
