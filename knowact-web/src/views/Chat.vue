<template>
  <div class="chat-shell">
    <div class="chat-side">
      <el-button type="primary" style="width: 100%" @click="newSession">+ 新建对话</el-button>
      <div class="muted" style="margin: 12px 2px 6px">我的会话</div>
      <div style="flex: 1; overflow-y: auto">
        <div v-for="s in mySessions" :key="s.id" class="session-item" :class="{ active: s.id === sessionId }" @click="openSession(s.id)">
          <div class="session-title">{{ s.title }}</div>
          <div class="muted">{{ s.messageCount }} 条消息 · {{ fmtTime(s.updatedAt) }}</div>
        </div>
        <div v-if="!mySessions.length" class="empty-tip">暂无会话，开始提问吧</div>
      </div>
    </div>

    <div class="chat-main">
      <div class="chat-top">
        <el-select v-model="kbIds" multiple collapse-tags collapse-tags-tooltip placeholder="默认检索全部知识库" style="width: 280px">
          <el-option v-for="kb in kbs" :key="kb.id" :label="`${kb.name}（${kb.chunkCount} 切片）`" :value="kb.id" />
        </el-select>
        <el-checkbox v-model="useTools">启用 Function Calling 工具</el-checkbox>
        <el-tag v-if="sessionId" type="info" effect="plain">会话 #{{ sessionId }}</el-tag>
      </div>

      <div ref="msgBox" class="chat-messages">
        <div v-if="!messages.length" style="padding: 30px 10px">
          <div style="font-size: 17px; font-weight: 600">你好，我是 KnowAct 智能助手</div>
          <div class="muted" style="margin: 8px 0 16px">
            支持混合检索 RAG 问答（引用溯源）、订单 / 课程库存查询、转人工工单、SSE 逐字流式输出
          </div>
          <div class="flex-row">
            <el-button v-for="q in examples" :key="q" round size="small" @click="input = q">{{ q }}</el-button>
          </div>
        </div>

        <div v-for="(m, i) in messages" :key="i" class="msg-row" :class="m.role === 'USER' ? 'user' : 'assistant'">
          <div class="msg-bubble">
            <template v-if="m.role === 'USER'">
              <div class="pre-wrap">{{ m.content }}</div>
            </template>
            <template v-else>
              <div class="pre-wrap" v-html="formatAnswer(m.content)"></div>
              <span v-if="m.streaming" class="muted">▍</span>
              <div v-if="m.error" style="color: #f56c6c; margin-top: 6px">{{ m.error }}</div>

              <div v-if="m.toolCalls && m.toolCalls.length" style="margin-top: 8px">
                <el-tooltip v-for="(t, ti) in m.toolCalls" :key="ti" placement="top" :content="`参数：${t.arguments}\n结果：${t.result}`">
                  <el-tag :type="t.success ? 'success' : 'danger'" size="small" effect="plain" style="margin-right: 6px; margin-bottom: 4px">
                    工具 {{ t.toolKey }} · {{ t.durationMs }} ms
                  </el-tag>
                </el-tooltip>
              </div>

              <div v-if="m.citations && m.citations.length && !m.streaming" style="margin-top: 10px">
                <el-collapse>
                  <el-collapse-item :title="`引用来源（${m.citations.length} 条，正文已引用 ${usedCount(m)} 条）`" name="citations">
                    <div v-for="c in m.citations" :key="c.index" class="cite-item" :class="{ used: c.used || cited(m, c.index) }">
                      <div class="cite-head">
                        <b>[{{ c.index }}] {{ c.docName }}</b>
                        <el-tag size="small" effect="plain">综合 {{ fmtScore(c.score) }}</el-tag>
                        <el-tag size="small" type="info" effect="plain">向量 {{ fmtScore(c.vectorScore) }}</el-tag>
                        <el-tag size="small" type="warning" effect="plain">关键词 {{ fmtScore(c.keywordScore) }}</el-tag>
                      </div>
                      <div class="cite-body">{{ c.content }}</div>
                    </div>
                  </el-collapse-item>
                </el-collapse>
              </div>

              <div v-if="!m.streaming" class="msg-meta">
                <el-tag v-if="m.confidence !== null && m.confidence !== undefined" size="small" :type="confType(m.confidence)">
                  置信度 {{ fmtScore(m.confidence) }}
                </el-tag>
                <el-tag v-if="m.latencyMs" size="small" type="info" effect="plain">{{ m.latencyMs }} ms</el-tag>
                <el-tag v-if="m.needHuman" size="small" type="danger" effect="dark">低置信 · 已自动转人工</el-tag>
                <el-tag v-if="m.ticketNo" size="small" type="warning">工单 {{ m.ticketNo }}</el-tag>
                <template v-if="m.messageId">
                  <el-button size="small" :type="feedbackState[m.messageId] === 'UP' ? 'success' : 'default'" round @click="sendFeedback(m, 'UP', i)">
                    👍 赞
                  </el-button>
                  <el-button size="small" :type="feedbackState[m.messageId] === 'DOWN' ? 'danger' : 'default'" round @click="openDislike(m, i)">
                    👎 踩
                  </el-button>
                </template>
                <el-button v-if="sessionId && !m.isTransferNote" size="small" type="primary" plain round @click="transferToHuman">转人工</el-button>
              </div>
            </template>
          </div>
        </div>
      </div>

      <div class="chat-input">
        <el-input
          v-model="input"
          type="textarea"
          :rows="2"
          resize="none"
          placeholder="输入问题，Enter 发送，Shift+Enter 换行"
          @keydown.enter.exact.prevent="send"
        />
        <div class="flex-row" style="margin-top: 8px; justify-content: space-between">
          <span class="muted">回答由大模型生成，请结合引用原文核对；低置信回答会自动生成人工工单</span>
          <el-button type="primary" :loading="streaming" :disabled="!input.trim()" @click="send">发送</el-button>
        </div>
      </div>
    </div>

    <el-dialog v-model="dislikeVisible" title="踩 + 纠错标注" width="560px">
      <el-form label-width="82px">
        <el-form-item label="问题原因">
          <el-select v-model="dislikeForm.reason" style="width: 100%">
            <el-option v-for="r in dislikeReasons" :key="r" :label="r" :value="r" />
          </el-select>
        </el-form-item>
        <el-form-item label="补充说明">
          <el-input v-model="dislikeForm.comment" type="textarea" :rows="2" placeholder="可选" />
        </el-form-item>
        <el-form-item label="正确回答">
          <el-input
            v-model="dislikeForm.correctedAnswer"
            type="textarea"
            :rows="4"
            placeholder="纠错标注：填写你认为正确的回答，后续可沉淀为待补充问答并写入知识库"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dislikeVisible = false">取消</el-button>
        <el-button type="primary" @click="submitDislike">提交反馈</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http, { currentUser, streamChat } from '../api/http'

const user = currentUser()
const kbs = ref([])
const kbIds = ref([])
const useTools = ref(true)
const sessions = ref([])
const sessionId = ref(null)
const messages = ref([])
const input = ref('')
const streaming = ref(false)
const msgBox = ref()
const feedbackState = reactive({})
const dislikeVisible = ref(false)
const dislikeTarget = ref(null)
const dislikeReasons = ['答案不完整', '答非所问', '内容有误', '知识库未覆盖', '其他']
const dislikeForm = reactive({ reason: '答案不完整', comment: '', correctedAnswer: '' })

const examples = [
  '无理由退货的期限是多久？',
  '帮我查一下订单 ORD20260001 的物流状态',
  'AI Agent 开发实战课还有名额吗？',
  '差旅住宿报销标准是多少？'
]

const mySessions = computed(() => sessions.value.filter((s) => s.userId === user?.id))

function fmtScore(v) {
  if (v === null || v === undefined || Number.isNaN(Number(v))) return '-'
  return Number(v).toFixed(3)
}
function confType(v) {
  if (v >= 0.6) return 'success'
  if (v >= 0.45) return 'warning'
  return 'danger'
}
function fmtTime(t) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(5, 16)
}
function usedCount(m) {
  return (m.citations || []).filter((c) => c.used || cited(m, c.index)).length
}
function cited(m, index) {
  return !!m.content && m.content.includes('[' + index + ']')
}
function formatAnswer(text) {
  if (!text) return ''
  let s = text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
  s = s.replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
  s = s.replace(/\[(\d+)\]/g, '<span class="cite-ref">[$1]</span>')
  s = s.replace(/\n/g, '<br/>')
  return s
}
function scrollBottom() {
  nextTick(() => {
    if (msgBox.value) msgBox.value.scrollTop = msgBox.value.scrollHeight
  })
}

async function loadKbs() {
  kbs.value = (await http.get('/knowledge/bases')) || []
}
async function loadSessions() {
  const data = await http.get('/ai/sessions', { params: { page: 1, size: 50 } })
  sessions.value = data?.list || []
}

function newSession() {
  sessionId.value = null
  messages.value = []
  scrollBottom()
}

async function openSession(id) {
  if (streaming.value) return
  const data = await http.get(`/ai/sessions/${id}`)
  sessionId.value = id
  messages.value = (data.messages || []).map((m) => ({
    messageId: m.id,
    role: m.role,
    content: m.content,
    citations: m.citations || [],
    toolCalls: m.toolCalls || [],
    confidence: m.confidence,
    needHuman: m.needHuman,
    ticketId: m.ticketId,
    ticketNo: m.ticketNo,
    latencyMs: m.latencyMs,
    streaming: false,
    error: null,
    isTransferNote: m.role === 'ASSISTANT' && !!m.ticketNo && (m.content || '').startsWith('已为您转接人工客服')
  }))
  scrollBottom()
}

async function send() {
  const text = input.value.trim()
  if (!text || streaming.value) return
  messages.value.push({ role: 'USER', content: text })
  const assistant = reactive({
    role: 'ASSISTANT',
    content: '',
    citations: [],
    toolCalls: [],
    streaming: true,
    confidence: null,
    latencyMs: null,
    needHuman: false,
    ticketId: null,
    ticketNo: null,
    messageId: null,
    error: null
  })
  messages.value.push(assistant)
  input.value = ''
  streaming.value = true
  scrollBottom()
  try {
    await streamChat(
      { sessionId: sessionId.value, message: text, kbIds: kbIds.value, useTools: useTools.value },
      {
        meta: (d) => {
          sessionId.value = d.sessionId
        },
        citations: (d) => {
          assistant.citations = d || []
        },
        delta: (d) => {
          assistant.content += typeof d === 'string' ? d : d.t || ''
          scrollBottom()
        },
        done: (d) => {
          assistant.messageId = d.messageId
          assistant.confidence = d.confidence
          assistant.needHuman = d.needHuman
          assistant.ticketId = d.ticketId
          assistant.ticketNo = d.ticketNo
          assistant.toolCalls = d.toolCalls || []
          assistant.latencyMs = d.latencyMs
          if (d.citations) assistant.citations = d.citations
          assistant.streaming = false
          loadSessions()
          scrollBottom()
        },
        error: (d) => {
          assistant.error = d.message || 'AI 服务异常'
          assistant.streaming = false
        }
      }
    )
  } catch (e) {
    assistant.error = e.message || '请求失败'
    assistant.streaming = false
  } finally {
    streaming.value = false
    scrollBottom()
  }
}

async function transferToHuman() {
  if (!sessionId.value) {
    ElMessage.warning('请先发起对话后再转人工')
    return
  }
  const data = await http.post('/ai/chat/transfer', { sessionId: sessionId.value })
  messages.value.push({
    role: 'ASSISTANT',
    messageId: data.messageId,
    content: data.message,
    citations: [],
    toolCalls: [],
    confidence: 1,
    needHuman: false,
    ticketId: data.ticketId,
    ticketNo: data.ticketNo,
    latencyMs: 0,
    streaming: false,
    error: null,
    isTransferNote: true
  })
  ElMessage.success(`已创建工单 ${data.ticketNo}`)
  loadSessions()
  scrollBottom()
}

async function sendFeedback(m, type, index) {
  if (!m.messageId || !sessionId.value) return
  const question = index > 0 && messages.value[index - 1]?.role === 'USER' ? messages.value[index - 1].content : undefined
  await http.post('/eval/feedback', {
    messageId: m.messageId,
    sessionId: sessionId.value,
    type,
    question,
    answer: m.content
  })
  feedbackState[m.messageId] = type
  ElMessage.success(type === 'UP' ? '感谢你的认可 👍' : '反馈已记录')
}

function openDislike(m, index) {
  dislikeTarget.value = { message: m, index }
  dislikeForm.reason = '答案不完整'
  dislikeForm.comment = ''
  dislikeForm.correctedAnswer = ''
  dislikeVisible.value = true
}

async function submitDislike() {
  const target = dislikeTarget.value
  if (!target) return
  const m = target.message
  const question = target.index > 0 && messages.value[target.index - 1]?.role === 'USER' ? messages.value[target.index - 1].content : undefined
  await http.post('/eval/feedback', {
    messageId: m.messageId,
    sessionId: sessionId.value,
    type: 'DOWN',
    reason: dislikeForm.reason,
    comment: dislikeForm.comment,
    correctedAnswer: dislikeForm.correctedAnswer,
    question,
    answer: m.content
  })
  feedbackState[m.messageId] = 'DOWN'
  dislikeVisible.value = false
  ElMessage.success('反馈已提交，可在「反馈闭环」中沉淀为待补充问答')
}

onMounted(async () => {
  try {
    await Promise.all([loadKbs(), loadSessions()])
  } catch (e) {
    // ignore
  }
})
</script>
