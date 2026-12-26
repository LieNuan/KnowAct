<template>
  <div class="login-wrap">
    <div class="login-card">
      <div class="login-title">KnowAct AI 平台</div>
      <div class="login-sub">多租户知识库 · RAG 问答 · Agent 工具调用 · 评测闭环</div>
      <el-tabs v-model="tab" stretch>
        <el-tab-pane label="登录" name="login">
          <el-form :model="loginForm" label-width="64px" @submit.prevent>
            <el-form-item label="用户名">
              <el-input v-model="loginForm.username" placeholder="请输入用户名" />
            </el-form-item>
            <el-form-item label="密码">
              <el-input v-model="loginForm.password" type="password" show-password placeholder="请输入密码" @keyup.enter="doLogin" />
            </el-form-item>
            <el-button type="primary" :loading="loading" style="width: 100%" @click="doLogin">登录</el-button>
          </el-form>
        </el-tab-pane>
        <el-tab-pane label="注册" name="register">
          <el-form :model="registerForm" label-width="76px" @submit.prevent>
            <el-form-item label="用户名">
              <el-input v-model="registerForm.username" placeholder="至少 3 个字符" />
            </el-form-item>
            <el-form-item label="密码">
              <el-input v-model="registerForm.password" type="password" show-password placeholder="至少 6 位" />
            </el-form-item>
            <el-form-item label="昵称">
              <el-input v-model="registerForm.nickname" placeholder="可选" />
            </el-form-item>
            <el-form-item label="租户代码">
              <el-input v-model="registerForm.tenantCode" placeholder="留空则创建新租户；填写 XC / YF 加入已有租户" />
            </el-form-item>
            <el-form-item label="租户名称">
              <el-input v-model="registerForm.tenantName" placeholder="新建租户时生效，可选" />
            </el-form-item>
            <el-button type="primary" :loading="loading" style="width: 100%" @click="doRegister">注册并登录</el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>
      <div class="demo-accounts">
        演示账号（密码均为 123456）：
        <div>
          <span class="demo-account" @click="fill('admin')">admin（星辰科技管理员）</span>
          <span class="demo-account" @click="fill('user1')">user1（普通用户）</span>
        </div>
        <div>
          <span class="demo-account" @click="fill('agent1')">agent1（客服）</span>
          <span class="demo-account" @click="fill('admin2')">admin2（云帆教育管理员）</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api/http'

const route = useRoute()
const router = useRouter()
const tab = ref('login')
const loading = ref(false)
const loginForm = reactive({ username: 'admin', password: '123456' })
const registerForm = reactive({ username: '', password: '', nickname: '', tenantCode: '', tenantName: '' })

function fill(name) {
  tab.value = 'login'
  loginForm.username = name
  loginForm.password = '123456'
}

function afterAuth(data) {
  localStorage.setItem('ka_token', data.token)
  localStorage.setItem('ka_user', JSON.stringify(data.user))
  ElMessage.success(`欢迎，${data.user.nickname || data.user.username}`)
  router.push(route.query.redirect || '/dashboard')
}

async function doLogin() {
  if (!loginForm.username || !loginForm.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    const data = await http.post('/auth/login', loginForm)
    afterAuth(data)
  } finally {
    loading.value = false
  }
}

async function doRegister() {
  loading.value = true
  try {
    const data = await http.post('/auth/register', registerForm)
    afterAuth(data)
  } finally {
    loading.value = false
  }
}
</script>
