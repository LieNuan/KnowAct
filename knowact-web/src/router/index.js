import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/login', name: 'login', component: () => import('../views/Login.vue'), meta: { public: true } },
  { path: '/', redirect: '/dashboard' },
  { path: '/dashboard', name: 'dashboard', component: () => import('../views/Dashboard.vue'), meta: { title: '评测看板' } },
  { path: '/chat', name: 'chat', component: () => import('../views/Chat.vue'), meta: { title: '智能问答' } },
  { path: '/knowledge', name: 'knowledge', component: () => import('../views/Knowledge.vue'), meta: { title: '知识库管理' } },
  { path: '/tools', name: 'tools', component: () => import('../views/Tools.vue'), meta: { title: '工具配置' } },
  { path: '/sessions', name: 'sessions', component: () => import('../views/Sessions.vue'), meta: { title: '会话监控' } },
  { path: '/tickets', name: 'tickets', component: () => import('../views/Tickets.vue'), meta: { title: '工单管理' } },
  { path: '/eval', name: 'eval', component: () => import('../views/Eval.vue'), meta: { title: '检索评测' } },
  { path: '/feedback', name: 'feedback', component: () => import('../views/Feedback.vue'), meta: { title: '反馈闭环' } }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to) => {
  const token = localStorage.getItem('ka_token')
  if (!to.meta.public && !token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.path === '/login' && token) {
    return { path: '/dashboard' }
  }
  return true
})

export default router
