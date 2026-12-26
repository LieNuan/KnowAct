<template>
  <div>
    <div class="page-card">
      <div class="card-title">
        <span>Function Calling 工具白名单</span>
        <span class="sub">仅 enabled=1 且 whitelisted=1 的工具会通过 Spring AI @Tool 暴露给大模型</span>
      </div>
      <el-alert type="info" :closable="false" show-icon style="margin-bottom: 12px">
        服务端基于 Spring AI Function Calling：ka-ai 通过 OpenFeign 调用各微服务内部接口（ka-biz 查订单/课程库存、ka-ticket 建工单、ka-knowledge 混合检索）。
        关闭白名单后模型无法调用对应工具，配置实时生效。
      </el-alert>
      <el-table :data="tools" size="small">
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="toolKey" label="工具标识" width="170">
          <template #default="{ row }"><span class="mono">{{ row.toolKey }}</span></template>
        </el-table-column>
        <el-table-column prop="displayName" label="显示名称" width="130" />
        <el-table-column prop="description" label="工具描述（给模型看的说明）" min-width="260" />
        <el-table-column prop="serviceName" label="所属服务" width="110">
          <template #default="{ row }"><el-tag size="small" effect="plain">{{ row.serviceName }}</el-tag></template>
        </el-table-column>
        <el-table-column prop="paramsHint" label="参数" width="170">
          <template #default="{ row }"><span class="muted">{{ row.paramsHint }}</span></template>
        </el-table-column>
        <el-table-column label="启用" width="80">
          <template #default="{ row }">
            <el-switch v-model="row.enabled" :active-value="1" :inactive-value="0" @change="updateTool(row)" />
          </template>
        </el-table-column>
        <el-table-column label="白名单" width="86">
          <template #default="{ row }">
            <el-switch v-model="row.whitelisted" :active-value="1" :inactive-value="0" @change="updateTool(row)" />
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="page-card">
      <div class="card-title">
        <span>工具调用日志</span>
        <span class="sub">t_ai_tool_log（租户维度）</span>
        <el-button size="small" @click="loadLogs">刷新</el-button>
      </div>
      <el-table :data="logs" size="small" v-loading="loadingLogs" empty-text="暂无工具调用记录">
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="sessionId" label="会话" width="70" />
        <el-table-column prop="toolKey" label="工具" width="160">
          <template #default="{ row }"><span class="mono">{{ row.toolKey }}</span></template>
        </el-table-column>
        <el-table-column prop="arguments" label="入参" min-width="180" show-overflow-tooltip />
        <el-table-column prop="result" label="返回结果" min-width="260" show-overflow-tooltip />
        <el-table-column label="结果" width="76">
          <template #default="{ row }">
            <el-tag size="small" :type="row.success ? 'success' : 'danger'">{{ row.success ? '成功' : '失败' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="durationMs" label="耗时" width="80">
          <template #default="{ row }">{{ row.durationMs }} ms</template>
        </el-table-column>
        <el-table-column prop="createdAt" label="时间" width="160">
          <template #default="{ row }">{{ fmtTime(row.createdAt) }}</template>
        </el-table-column>
      </el-table>
      <div style="margin-top: 12px; display: flex; justify-content: flex-end">
        <el-pagination
          background
          layout="total, prev, pager, next"
          :total="logTotal"
          :page-size="logSize"
          :current-page="logPage"
          @current-change="onLogPage"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../api/http'

const tools = ref([])
const logs = ref([])
const logTotal = ref(0)
const logPage = ref(1)
const logSize = 10
const loadingLogs = ref(false)

function fmtTime(t) {
  return t ? String(t).replace('T', ' ').slice(0, 19) : ''
}

async function loadTools() {
  tools.value = (await http.get('/ai/tools')) || []
}
async function loadLogs() {
  loadingLogs.value = true
  try {
    const data = await http.get('/ai/tools/logs', { params: { page: logPage.value, size: logSize } })
    logs.value = data?.list || []
    logTotal.value = data?.total || 0
  } finally {
    loadingLogs.value = false
  }
}
async function updateTool(row) {
  await http.put(`/ai/tools/${row.id}`, { enabled: row.enabled, whitelisted: row.whitelisted })
  ElMessage.success(`${row.displayName}：${row.enabled && row.whitelisted ? '已加入白名单' : '已禁用'}`)
  await loadTools()
}
function onLogPage(p) {
  logPage.value = p
  loadLogs()
}

onMounted(async () => {
  try {
    await Promise.all([loadTools(), loadLogs()])
  } catch (e) {
    // ignore
  }
})
</script>
