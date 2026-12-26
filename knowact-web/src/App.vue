<template>
  <router-view v-if="isPublic" />
  <el-container v-else class="layout">
    <el-aside width="212px" class="aside">
      <div class="brand">
        <div class="brand-logo">KA</div>
        <div>
          <div class="brand-name">KnowAct</div>
          <div class="brand-sub">AI 全栈平台</div>
        </div>
      </div>
      <el-menu :default-active="route.path" router class="menu">
        <el-menu-item index="/dashboard">
          <el-icon><DataAnalysis /></el-icon><span>评测看板</span>
        </el-menu-item>
        <el-menu-item index="/chat">
          <el-icon><ChatDotRound /></el-icon><span>智能问答</span>
        </el-menu-item>
        <el-menu-item index="/knowledge">
          <el-icon><Collection /></el-icon><span>知识库管理</span>
        </el-menu-item>
        <el-menu-item index="/tools">
          <el-icon><Tools /></el-icon><span>工具配置</span>
        </el-menu-item>
        <el-menu-item index="/sessions">
          <el-icon><Monitor /></el-icon><span>会话监控</span>
        </el-menu-item>
        <el-menu-item index="/tickets">
          <el-icon><Tickets /></el-icon><span>工单管理</span>
        </el-menu-item>
        <el-menu-item index="/eval">
          <el-icon><TrendCharts /></el-icon><span>检索评测</span>
        </el-menu-item>
        <el-menu-item index="/feedback">
          <el-icon><ChatLineSquare /></el-icon><span>反馈闭环</span>
        </el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <div class="page-title">{{ route.meta.title || 'KnowAct' }}</div>
        <div class="user-box">
          <el-tag v-if="user" effect="plain" round>{{ user.tenantName }} · {{ user.nickname || user.username }}</el-tag>
          <el-tag v-if="user" type="info" effect="plain" round>{{ roleText }}</el-tag>
          <el-button link type="primary" @click="logout">退出登录</el-button>
        </div>
      </el-header>
      <el-main class="main">
        <router-view />
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { currentUser } from './api/http'

const route = useRoute()
const router = useRouter()
const user = ref(currentUser())
const isPublic = computed(() => !!route.meta.public)

const roleText = computed(() => {
  const map = { ADMIN: '管理员', AGENT: '客服', USER: '普通用户' }
  return map[user.value?.role] || user.value?.role || ''
})

watch(() => route.fullPath, () => {
  user.value = currentUser()
})

function logout() {
  localStorage.removeItem('ka_token')
  localStorage.removeItem('ka_user')
  router.push('/login')
}
</script>
