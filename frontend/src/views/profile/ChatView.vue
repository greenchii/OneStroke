<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  listConversations,
  listMessages,
  markConversationRead,
  sendChatMessage,
} from '../../api/chat'
import { uploadChatImage } from '../../api/file'
import { connectRealtime } from '../../services/realtime'
import { useAuthStore } from '../../stores/auth'

const PAGE_SIZE = 20
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()

const conversations = ref([])
const activeId = ref(null)
const messages = ref([])
const beforeId = ref(null)
const hasMore = ref(false)
const draft = ref('')
const loading = ref(false)
const historyLoading = ref(false)
const sending = ref(false)
const uploading = ref(false)
const error = ref('')
const realtimeState = ref('')
let disconnectRealtime
let conversationRequest = 0
let primaryHistoryRequest = 0
let compensationHistoryRequest = 0
let disposed = false

const activeConversation = computed(() => (
  conversations.value.find((conversation) => conversation.id === activeId.value) || null
))

function asConversationId(value) {
  const id = Number(value)
  return Number.isSafeInteger(id) && id > 0 ? id : null
}

function formatTime(value) {
  if (!value) return ''
  return new Intl.DateTimeFormat('zh-CN', {
    month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit', hour12: false,
  }).format(new Date(value))
}

function sameMessage(left, right) {
  return Boolean(
    (left.clientMessageId && right.clientMessageId && left.clientMessageId === right.clientMessageId)
    || (left.id && right.id && left.id === right.id),
  )
}

function sortMessages(items) {
  return [...items].sort((left, right) => {
    if (left.id && right.id) return left.id - right.id
    if (left.id) return -1
    if (right.id) return 1
    return String(left.sentAt || '').localeCompare(String(right.sentAt || ''))
  })
}

function mergeMessageLists(current, incoming) {
  const merged = [...current]
  for (const incomingMessage of incoming) {
    const message = incomingMessage.id
      ? { ...incomingMessage, pending: false, sendState: 'sent', sendError: '', retryPayload: null }
      : incomingMessage
    const index = merged.findIndex((item) => sameMessage(item, message))
    if (index === -1) merged.push(message)
    else merged.splice(index, 1, { ...merged[index], ...message, pending: false })
  }
  return sortMessages(merged)
}

function mergeMessage(message) {
  messages.value = mergeMessageLists(messages.value, [message])
}

function setOperationError(conversationId, message) {
  if (!disposed && activeId.value === conversationId) error.value = message
}

function sendFailureMessage(requestError) {
  return requestError?.status === 409
    ? '消息编号冲突，请修改内容后重新发送'
    : requestError?.message || '消息发送失败'
}

function sendStateLabel(message) {
  if (!message.mine) return ''
  if (message.sendState === 'sending') return '发送中'
  if (message.sendState === 'failed') return message.sendError || '发送失败'
  return '已发送'
}

function validUploadedUrl(value) {
  if (typeof value !== 'string' || !value.trim()) return null
  try {
    const url = new URL(value.trim())
    return url.protocol === 'http:' || url.protocol === 'https:' ? url.href : null
  } catch {
    return null
  }
}

async function refreshConversations() {
  const request = ++conversationRequest
  const result = await listConversations()
  if (disposed || request !== conversationRequest) return
  conversations.value = result
}

async function loadHistory(id, { mode = 'replace' } = {}) {
  const older = mode === 'prepend'
  const compensation = mode === 'merge'
  if (!id || disposed || (older && historyLoading.value)) return
  const request = compensation ? ++compensationHistoryRequest : ++primaryHistoryRequest
  const isCurrent = () => (
    !disposed
    && id === activeId.value
    && request === (compensation ? compensationHistoryRequest : primaryHistoryRequest)
  )
  const params = older ? { beforeId: beforeId.value, pageSize: PAGE_SIZE } : { pageSize: PAGE_SIZE }
  if (!compensation) historyLoading.value = true
  if (activeId.value === id) error.value = ''
  try {
    const page = await listMessages(id, params)
    if (!isCurrent()) return
    messages.value = mergeMessageLists(messages.value, page.items)
    if (!compensation) {
      beforeId.value = page.nextBeforeId
      hasMore.value = page.hasMore
    }
    if (mode !== 'prepend') {
      await markConversationRead(id, {})
      if (!isCurrent()) return
      const conversation = conversations.value.find((item) => item.id === id)
      if (conversation) conversation.unreadCount = 0
    }
  } catch (requestError) {
    if (isCurrent()) {
      error.value = requestError.message || '聊天记录加载失败'
    }
  } finally {
    if (isCurrent() && !compensation) historyLoading.value = false
  }
}

async function activateConversation(id, { navigate = false } = {}) {
  if (!id) return
  primaryHistoryRequest += 1
  compensationHistoryRequest += 1
  activeId.value = id
  messages.value = []
  beforeId.value = null
  hasMore.value = false
  if (navigate) await router.push(`/chat/${id}`)
  if (disposed || id !== activeId.value) return
  await loadHistory(id)
}

async function sendPayload(operationConversationId, payload, optimistic) {
  if (!operationConversationId || disposed || sending.value || uploading.value) return false
  sending.value = true
  const pendingMessage = {
    ...optimistic,
    conversationId: operationConversationId,
    sendState: 'sending',
    sendError: '',
    retryPayload: payload,
  }
  if (activeId.value === operationConversationId) {
    error.value = ''
    mergeMessage(pendingMessage)
  }
  try {
    const acknowledged = await sendChatMessage(operationConversationId, payload)
    if (disposed) return false
    if (activeId.value === operationConversationId) {
      mergeMessage({ ...acknowledged, sendState: 'sent', sendError: '', retryPayload: null })
    }
    void refreshConversations().catch((requestError) => {
      setOperationError(operationConversationId, requestError.message || '会话刷新失败')
    })
    return true
  } catch (requestError) {
    const confirmedByRealtime = activeId.value === operationConversationId
      && messages.value.some((message) => (
        message.id && message.clientMessageId === payload.clientMessageId
      ))
    if (!disposed && confirmedByRealtime) return true

    const failureMessage = sendFailureMessage(requestError)
    if (!disposed && activeId.value === operationConversationId) {
      mergeMessage({
        ...pendingMessage,
        sendState: 'failed',
        sendError: failureMessage,
        retryPayload: payload,
      })
      error.value = failureMessage
    }
    return false
  } finally {
    if (!disposed) sending.value = false
  }
}

async function retryMessage(message) {
  if (message.sendState !== 'failed' || !message.retryPayload) return
  await sendPayload(message.conversationId, message.retryPayload, message)
}

async function sendText() {
  const content = draft.value.trim()
  if (!content || sending.value || uploading.value || !activeId.value) return
  const operationConversationId = activeId.value
  const clientMessageId = crypto.randomUUID()
  const payload = { clientMessageId, type: 'text', content, image: null }
  draft.value = ''
  await sendPayload(operationConversationId, payload, {
    ...payload, conversationId: operationConversationId, mine: true, pending: true,
  })
}

async function sendImage(event) {
  const input = event.currentTarget || event.target
  const file = input.files?.[0]
  if (!file || uploading.value || sending.value || !activeId.value) return
  const operationConversationId = activeId.value
  uploading.value = true
  error.value = ''
  try {
    const uploaded = await uploadChatImage(file)
    if (disposed) return
    const image = validUploadedUrl(uploaded?.url)
    if (!image) throw new Error('图片上传结果无效')
    const clientMessageId = crypto.randomUUID()
    const payload = {
      clientMessageId, type: 'image', content: null, image,
    }
    uploading.value = false
    await sendPayload(operationConversationId, payload, {
      ...payload, conversationId: operationConversationId, mine: true, pending: true,
    })
  } catch (requestError) {
    setOperationError(operationConversationId, requestError.message || '图片上传失败')
  } finally {
    if (!disposed) {
      uploading.value = false
      if (input) input.value = ''
    }
  }
}

function updateConversation(payload) {
  if (disposed) return
  const index = conversations.value.findIndex((item) => item.id === payload.conversationId)
  if (index === -1) {
    void refreshConversations().catch(() => {})
    return
  }
  const updated = { ...conversations.value[index], ...payload }
  if (payload.conversationId === activeId.value) updated.unreadCount = 0
  conversations.value.splice(index, 1)
  conversations.value.unshift(updated)
}

function handleRealtimeEvent(event) {
  if (disposed) return
  const payload = event?.payload || {}
  if (event?.type === 'CHAT_MESSAGE_CREATED') {
    if (payload.conversationId === activeId.value) {
      mergeMessage(payload)
      void loadHistory(activeId.value, { mode: 'merge' })
    }
    void refreshConversations().catch(() => {})
  } else if (event?.type === 'CONVERSATION_UPDATED') {
    updateConversation(payload)
    void refreshConversations().catch(() => {})
  } else if (event?.type === 'CONVERSATION_CREATED') {
    void refreshConversations().catch(() => {})
  }
}

function handleRealtimeState(state) {
  if (disposed) return
  const wasReconnecting = realtimeState.value === 'reconnecting'
  realtimeState.value = state
  if (state === 'connected' && wasReconnecting) {
    void (async () => {
      try {
        await refreshConversations()
        if (disposed) return
        if (activeId.value) await loadHistory(activeId.value, { mode: 'merge' })
      } catch (requestError) {
        if (!disposed) error.value = requestError.message || '聊天刷新失败'
      }
    })()
  }
}

async function normalizeRouteSelection(value) {
  if (disposed || !conversations.value.length) return
  const requestedId = asConversationId(value)
  const requestedExists = conversations.value.some((item) => item.id === requestedId)
  const selectedId = requestedExists ? requestedId : conversations.value[0].id
  if (!requestedExists) {
    try {
      await router.replace(`/chat/${selectedId}`)
    } catch (requestError) {
      if (!disposed) error.value = requestError.message || '会话路由更新失败'
    }
    if (disposed) return
  }
  if (selectedId !== activeId.value) await activateConversation(selectedId)
}

onMounted(async () => {
  loading.value = true
  try {
    await refreshConversations()
    if (disposed) return
    await normalizeRouteSelection(route.params.conversationId)
    if (disposed) return
  } catch (requestError) {
    if (!disposed) error.value = requestError.message || '会话加载失败'
  } finally {
    if (!disposed) loading.value = false
  }

  if (disposed) return
  if (typeof auth.token === 'string' && auth.token.trim()) {
    const disconnect = connectRealtime({
      token: auth.token,
      onEvent: handleRealtimeEvent,
      onState: handleRealtimeState,
    })
    if (disposed) disconnect()
    else disconnectRealtime = disconnect
  } else {
    realtimeState.value = '请先登录，实时连接不可用'
  }
})

watch(() => route.params.conversationId, (value) => {
  void normalizeRouteSelection(value)
})

onUnmounted(() => {
  disposed = true
  conversationRequest += 1
  primaryHistoryRequest += 1
  compensationHistoryRequest += 1
  disconnectRealtime?.()
})
</script>

<template>
  <div class="chat-page">
    <aside class="chat-list">
      <h3>消息列表</h3>
      <div v-if="loading" class="chat-state">加载中...</div>
      <div v-else-if="!conversations.length" class="chat-state">暂无会话</div>
      <div v-if="!activeConversation && error" data-test="chat-error" class="chat-notice error">{{ error }}</div>
      <div v-if="!activeConversation && realtimeState" data-test="realtime-status" class="chat-notice">{{ realtimeState }}</div>
      <button
        v-for="conversation in conversations"
        :key="conversation.id"
        :data-test="`conversation-${conversation.id}`"
        class="chat-contact"
        :class="{ active: conversation.id === activeId }"
        type="button"
        @click="activateConversation(conversation.id, { navigate: true })"
      >
        <span>{{ conversation.peerUser?.avatarText || conversation.peerUser?.name?.slice(0, 1) }}</span>
        <div>
          <strong>{{ conversation.peerUser?.name }}</strong>
          <p>{{ conversation.lastMessage || '开始聊天吧' }}</p>
        </div>
        <em>
          {{ formatTime(conversation.lastMessageAt) }}
          <b v-if="conversation.unreadCount" class="unread">{{ conversation.unreadCount }}</b>
        </em>
      </button>
    </aside>

    <section v-if="activeConversation" class="chat-main">
      <header class="chat-header">
        <router-link to="/messages">‹</router-link>
        <span>{{ activeConversation.peerUser?.avatarText || activeConversation.peerUser?.name?.slice(0, 1) }}</span>
        <div>
          <strong>{{ activeConversation.peerUser?.name }}</strong>
          <p>{{ activeConversation.peerUser?.grade || (activeConversation.peerUser?.role === 'teacher' ? '教师' : '书法爱好者') }}</p>
        </div>
        <b>{{ realtimeState === 'reconnecting' ? '重连中...' : '' }}</b>
      </header>

      <main class="chat-body" data-test="chat-messages">
        <button v-if="hasMore" data-test="load-more" class="load-more" :disabled="historyLoading" @click="loadHistory(activeId, { mode: 'prepend' })">
          {{ historyLoading ? '加载中...' : '加载更早消息' }}
        </button>
        <div
          v-for="(message, index) in messages"
          :key="message.id || message.clientMessageId || index"
          class="bubble-row"
          :class="message.mine ? 'right' : 'left'"
          :data-client-message-id="message.clientMessageId || undefined"
        >
          <span v-if="!message.mine">{{ activeConversation.peerUser?.avatarText || activeConversation.peerUser?.name?.slice(0, 1) }}</span>
          <div class="bubble-content">
            <p v-if="message.type === 'text'" data-test="message-text" :class="{ pending: message.sendState === 'sending' }">{{ message.content }}</p>
            <img v-else-if="message.type === 'image'" :src="message.image" alt="聊天图片" :class="{ pending: message.sendState === 'sending' }" />
            <small v-if="message.mine" data-test="message-status" :class="{ failed: message.sendState === 'failed' }">
              {{ sendStateLabel(message) }}
              <button
                v-if="message.sendState === 'failed'"
                data-test="message-retry"
                type="button"
                :disabled="sending || uploading"
                @click="retryMessage(message)"
              >重试</button>
            </small>
          </div>
        </div>
        <div v-if="error" data-test="chat-error" class="chat-error">{{ error }}</div>
      </main>

      <footer class="chat-input">
        <label class="image-picker" :class="{ disabled: uploading || sending }">
          {{ uploading ? '上传中' : '图片' }}
          <input
            data-test="chat-image-input"
            type="file"
            accept="image/jpeg,image/png,image/webp"
            :disabled="uploading || sending"
            @change="sendImage"
          />
        </label>
        <input v-model="draft" data-test="chat-input" placeholder="发消息..." :disabled="uploading" @keyup.enter="sendText" />
        <button data-test="chat-send" class="send" type="button" :disabled="sending || uploading || !draft.trim()" @click="sendText">➤</button>
      </footer>
    </section>
    <section v-else class="chat-empty">选择一个会话开始聊天</section>
  </div>
</template>

<style scoped>
.chat-page { margin: -24px -24px -40px; height: 100vh; display: grid; grid-template-columns: 285px 1fr; background: #f2f2f4; }
.chat-list { overflow-y: auto; border-right: 1px solid #ddd; background: #fff; }
.chat-list h3 { height: 44px; margin: 0; padding: 0 14px; line-height: 44px; }
.chat-state, .chat-empty { padding: 28px; color: var(--muted); text-align: center; }
.chat-notice { margin: 8px 14px; padding: 10px; border-radius: 10px; color: var(--muted); background: var(--primary-faint); font-size: 12px; }
.chat-notice.error { color: #d44; background: #fff0f0; }
.chat-contact { width: 100%; min-height: 70px; padding: 8px 14px; display: grid; grid-template-columns: 44px 1fr 62px; gap: 10px; align-items: center; border: 0; text-align: left; background: #fff; cursor: pointer; }
.chat-contact.active { background: var(--primary-soft); }
.chat-contact span, .chat-header span, .bubble-row > span { width: 40px; height: 40px; border-radius: 50%; display: grid; place-items: center; color: #16b887; background: #def8ed; font-weight: 900; }
.chat-contact p, .chat-contact em, .chat-header p { overflow: hidden; margin: 2px 0 0; color: var(--muted); font-size: 12px; font-style: normal; text-overflow: ellipsis; white-space: nowrap; }
.chat-contact em { text-align: right; }
.unread { min-width: 18px; height: 18px; margin: 4px 0 0 auto; display: grid; place-items: center; border-radius: 9px; color: #fff; background: var(--primary); }
.chat-main { min-width: 0; display: grid; grid-template-rows: 64px 1fr 64px; }
.chat-header { padding: 0 24px; display: grid; grid-template-columns: 24px 42px 1fr 80px; align-items: center; gap: 12px; border-bottom: 1px solid #ddd; background: #fff; }
.chat-header a { font-size: 30px; }
.chat-header b { color: var(--muted); font-size: 12px; text-align: right; }
.chat-body { overflow-y: auto; position: relative; padding: 16px 20px; }
.load-more { margin: 0 auto 20px; display: block; border: 0; color: var(--primary); background: transparent; cursor: pointer; }
.bubble-row { display: flex; align-items: flex-start; gap: 12px; margin-bottom: 20px; }
.bubble-content { max-width: 420px; display: grid; gap: 4px; }
.bubble-row p { margin: 0; padding: 12px 16px; border-radius: 14px; background: #fff; }
.bubble-row.right { justify-content: flex-end; }
.bubble-row.right p { color: #fff; background: var(--primary); }
.bubble-row img { width: 225px; max-height: 240px; border-radius: 12px; object-fit: cover; }
.bubble-content small { color: var(--muted); font-size: 11px; text-align: right; }
.bubble-content small.failed { color: #d44; }
.bubble-content small button { margin-left: 6px; padding: 0; border: 0; color: inherit; background: transparent; cursor: pointer; text-decoration: underline; }
.bubble-content small button:disabled { opacity: .55; cursor: default; }
.pending { opacity: .55; }
.chat-error { color: #d44; text-align: center; }
.chat-input { padding: 12px 16px; display: grid; grid-template-columns: 62px 1fr 44px; gap: 12px; border-top: 1px solid #ddd; background: #fff; }
.chat-input > input { border: 0; border-radius: 999px; padding: 0 18px; background: #f2f2f4; outline: 0; }
.image-picker { display: grid; place-items: center; border-radius: 12px; color: var(--primary); background: var(--primary-faint); cursor: pointer; font-size: 13px; }
.image-picker.disabled { opacity: .55; cursor: default; }
.image-picker input { display: none; }
.chat-input button { border: 0; border-radius: 50%; color: #fff; background: var(--primary); cursor: pointer; }
.chat-input button:disabled { opacity: .45; cursor: default; }
@media (max-width: 760px) { .chat-page { grid-template-columns: 110px 1fr; } .chat-contact { grid-template-columns: 38px 1fr; padding: 8px; } .chat-contact em, .chat-contact p { display: none; } }
</style>
