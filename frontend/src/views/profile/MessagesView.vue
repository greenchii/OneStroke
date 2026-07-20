<script setup>
import { computed, onMounted, onUnmounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Bell, ChatDotRound, Lightning, Star, User } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import {
  listNotifications,
  markAllNotificationsRead,
  markNotificationRead,
} from '../../api/notification'
import {
  acceptFriendRequest,
  createFriendRequest,
  listFriendRequests,
  listFriends,
  rejectFriendRequest,
  searchUsers,
} from '../../api/friend'
import { connectRealtime } from '../../services/realtime'
import { useAuthStore } from '../../stores/auth'

const PAGE_SIZE = 10
const router = useRouter()
const auth = useAuthStore()

const activeType = ref('all')
const pageNum = ref(1)
const total = ref(0)
const items = ref([])
const categoryCounts = ref({ all: 0, like: 0, comment: 0, follow: 0, system: 0, friend: 0 })
const unreadCount = ref(0)
const friendRequests = ref([])
const notificationLoading = ref(false)
const friendLoading = ref(false)
const actionLoading = ref(false)
const error = ref('')
const searchKeyword = ref('')
const searchResults = ref([])
const searchLoading = ref(false)
const sentRequestIds = reactive(new Set())
const serverPendingTargetIds = reactive(new Set())
const friendIds = reactive(new Set())
const processedRequestIds = reactive(new Set())
const latestAccepted = ref(null)
const processingIds = reactive(new Set())
const realtimeStatus = ref('')
const relationshipStatus = ref('')
let notificationRequestSequence = 0
let friendRequestSequence = 0
let relationshipRequestSequence = 0
let disconnectRealtime

const categories = computed(() => [
  { key: 'all', label: '全部', count: categoryCounts.value.all, icon: Bell },
  { key: 'like', label: '点赞', count: categoryCounts.value.like, icon: Star },
  { key: 'comment', label: '评论', count: categoryCounts.value.comment, icon: ChatDotRound },
  { key: 'follow', label: '关注', count: categoryCounts.value.follow, icon: User },
  { key: 'system', label: '系统通知', count: categoryCounts.value.system, icon: Lightning },
  { key: 'friend', label: '好友申请', count: categoryCounts.value.friend, icon: User },
])

const pageCount = computed(() => Math.max(1, Math.ceil(total.value / PAGE_SIZE)))
const displayedItems = computed(() => activeType.value === 'friend' ? friendRequests.value : items.value)
const loading = computed(() => (
  actionLoading.value || (activeType.value === 'friend' ? friendLoading.value : notificationLoading.value)
))

function roleLabel(role) {
  return role === 'teacher' ? '教师' : role === 'student' ? '学生' : '用户'
}

function formatTime(value) {
  if (!value) return ''
  return new Intl.DateTimeFormat('zh-CN', {
    month: 'numeric', day: 'numeric', hour: '2-digit', minute: '2-digit', hour12: false,
  }).format(new Date(value))
}

async function loadNotifications() {
  const sequence = ++notificationRequestSequence
  const snapshot = {
    type: activeType.value === 'friend' ? 'all' : activeType.value,
    pageNum: pageNum.value,
  }
  notificationLoading.value = true
  if (activeType.value !== 'friend') error.value = ''
  try {
    const result = await listNotifications({
      type: snapshot.type,
      pageNum: snapshot.pageNum,
      pageSize: PAGE_SIZE,
    })
    if (sequence !== notificationRequestSequence) return
    unreadCount.value = result.unreadCount
    categoryCounts.value = result.categoryCounts
    if (activeType.value === snapshot.type && pageNum.value === snapshot.pageNum) {
      items.value = result.items
      total.value = result.total
    }
  } catch (requestError) {
    if (sequence === notificationRequestSequence && activeType.value !== 'friend') {
      error.value = requestError.message || '消息加载失败'
    }
  } finally {
    if (sequence === notificationRequestSequence) notificationLoading.value = false
  }
}

async function loadFriendRequests() {
  const sequence = ++friendRequestSequence
  const snapshot = { pageNum: pageNum.value }
  friendLoading.value = true
  if (activeType.value === 'friend') error.value = ''
  try {
    const result = await listFriendRequests({
      type: 'received', status: 'pending', pageNum: snapshot.pageNum, pageSize: PAGE_SIZE,
    })
    if (sequence !== friendRequestSequence) return
    const pendingItems = result.items.filter((request) => (
      request.status === 'pending' && !processedRequestIds.has(request.id)
    ))
    friendRequests.value = pendingItems
    if (activeType.value === 'friend' && pageNum.value === snapshot.pageNum) {
      total.value = Math.max(0, result.total - (result.items.length - pendingItems.length))
    }
  } catch (requestError) {
    if (sequence === friendRequestSequence && activeType.value === 'friend') {
      error.value = requestError.message || '好友申请加载失败'
    }
  } finally {
    if (sequence === friendRequestSequence) friendLoading.value = false
  }
}

async function loadRelationships() {
  const sequence = ++relationshipRequestSequence
  relationshipStatus.value = '正在同步好友关系...'
  try {
    const [friends, sentRequests] = await Promise.all([
      listFriends(),
      listFriendRequests({ type: 'sent', status: 'pending', pageNum: 1, pageSize: 100 }),
    ])
    if (sequence !== relationshipRequestSequence) return
    friendIds.clear()
    friends.forEach((friend) => friendIds.add(friend.id))
    serverPendingTargetIds.clear()
    sentRequests.items.forEach((request) => serverPendingTargetIds.add(request.user.id))
    sentRequestIds.clear()
    relationshipStatus.value = ''
  } catch (requestError) {
    if (sequence === relationshipRequestSequence) {
      relationshipStatus.value = requestError.message || '好友关系同步失败'
    }
  }
}

async function selectCategory(type) {
  if (activeType.value === type) return
  activeType.value = type
  pageNum.value = 1
  total.value = 0
  items.value = []
  friendRequests.value = []
  if (type === 'friend') await loadFriendRequests()
  else await loadNotifications()
}

async function changePage(nextPage) {
  if (nextPage < 1 || nextPage > pageCount.value) return
  pageNum.value = nextPage
  if (activeType.value === 'friend') await loadFriendRequests()
  else await loadNotifications()
}

async function markRead(id) {
  processingIds.add(id)
  try {
    await markNotificationRead(id)
    await loadNotifications()
  } catch (requestError) {
    ElMessage.error(requestError.message || '标记已读失败')
  } finally {
    processingIds.delete(id)
  }
}

async function markAllRead() {
  actionLoading.value = true
  try {
    await markAllNotificationsRead()
    await loadNotifications()
  } catch (requestError) {
    error.value = requestError.message || '标记全部已读失败'
  } finally {
    actionLoading.value = false
  }
}

async function acceptRequest(requestId) {
  processingIds.add(requestId)
  try {
    const result = await acceptFriendRequest(requestId)
    const acceptedRequest = friendRequests.value.find((request) => request.id === requestId)
    processedRequestIds.add(requestId)
    friendRequests.value = friendRequests.value.filter((request) => request.id !== requestId)
    total.value = Math.max(0, total.value - 1)
    latestAccepted.value = {
      requestId,
      conversationId: result.conversationId,
      name: acceptedRequest?.user?.name || '新好友',
    }
    ElMessage.success('已接受好友申请')
    await loadFriendRequests()
  } catch (requestError) {
    ElMessage.error(requestError.message || '接受好友申请失败')
  } finally {
    processingIds.delete(requestId)
  }
}

async function rejectRequest(requestId) {
  processingIds.add(requestId)
  try {
    await rejectFriendRequest(requestId)
    processedRequestIds.add(requestId)
    friendRequests.value = friendRequests.value.filter((request) => request.id !== requestId)
    total.value = Math.max(0, total.value - 1)
    ElMessage.success('已拒绝好友申请')
    await loadFriendRequests()
  } catch (requestError) {
    ElMessage.error(requestError.message || '拒绝好友申请失败')
  } finally {
    processingIds.delete(requestId)
  }
}

async function findUsers() {
  searchLoading.value = true
  try {
    const result = await searchUsers({ keyword: searchKeyword.value.trim(), pageNum: 1, pageSize: PAGE_SIZE })
    searchResults.value = result.items
  } catch (requestError) {
    ElMessage.error(requestError.message || '用户搜索失败')
  } finally {
    searchLoading.value = false
  }
}

async function sendRequest(userId) {
  processingIds.add(userId)
  try {
    await createFriendRequest({ targetUserId: userId, message: '' })
    sentRequestIds.add(userId)
    ElMessage.success('好友申请已发送')
    await loadRelationships()
  } catch (requestError) {
    ElMessage.error(requestError.message || '好友申请发送失败')
  } finally {
    processingIds.delete(userId)
  }
}

function relationshipLabel(userId) {
  if (friendIds.has(userId)) return '已是好友'
  if (sentRequestIds.has(userId) || serverPendingTargetIds.has(userId)) return '已申请'
  return '加好友'
}

function hasRelationship(userId) {
  return friendIds.has(userId) || sentRequestIds.has(userId) || serverPendingTargetIds.has(userId)
}

function handleRealtimeEvent(event) {
  if (['NOTIFICATION_CREATED', 'NOTIFICATION_READ'].includes(event.type)) loadNotifications()
  if (event.type?.startsWith('FRIEND_REQUEST_')) {
    loadFriendRequests()
    loadRelationships()
  }
}

onMounted(() => {
  loadNotifications()
  loadRelationships()
  if (typeof auth.token !== 'string' || auth.token.trim() === '') {
    realtimeStatus.value = '请登录后接收实时消息'
    return
  }
  try {
    realtimeStatus.value = '正在连接实时消息...'
    disconnectRealtime = connectRealtime({
      token: auth.token,
      onEvent: handleRealtimeEvent,
      onState: (state) => {
        realtimeStatus.value = state === 'connected' ? '实时消息已连接' : '实时消息重连中...'
      },
    })
  } catch (connectError) {
    realtimeStatus.value = connectError.message || '实时消息暂不可用'
  }
})

onUnmounted(() => disconnectRealtime?.())
</script>

<template>
  <div class="messages-page plain-page">
    <header class="plain-header">
      <div>
        <h1>消息通知</h1>
        <span data-test="unread-count">{{ unreadCount }} 条未读</span>
        <span data-test="realtime-status"> · {{ realtimeStatus }}</span>
      </div>
      <button
        data-test="mark-all-read"
        type="button"
        :disabled="loading || unreadCount === 0"
        @click="markAllRead"
      >
        全部已读
      </button>
    </header>

    <div class="messages-layout">
      <aside class="message-cats">
        <h3>消息分类</h3>
        <button
          v-for="category in categories"
          :key="category.key"
          type="button"
          :data-test="`category-${category.key}`"
          :class="{ active: activeType === category.key }"
          @click="selectCategory(category.key)"
        >
          <el-icon><component :is="category.icon" /></el-icon>
          <span>{{ category.label }}</span>
          <b v-if="category.count">{{ category.count }}</b>
        </button>
        <em>{{ unreadCount }} 条未读</em>
      </aside>

      <main class="message-list">
        <div v-if="loading" class="state-card" data-test="loading-state">正在加载...</div>
        <div v-else-if="error" class="state-card error-state" data-test="error-state">
          <strong>加载失败</strong>
          <p>{{ error }}</p>
          <button type="button" @click="activeType === 'friend' ? loadFriendRequests() : loadNotifications()">重试</button>
        </div>
        <div v-else-if="displayedItems.length === 0 && !(activeType === 'friend' && latestAccepted)" class="state-card" data-test="empty-state">
          {{ activeType === 'friend' ? '暂无好友申请' : '暂无消息' }}
        </div>

        <article v-if="activeType === 'friend' && latestAccepted" class="accepted-card">
          <div class="msg-icon avatar">✓</div>
          <div class="message-body">
            <strong>已和 {{ latestAccepted.name }} 成为好友</strong>
            <p>现在可以开始聊天了</p>
          </div>
          <button
            :data-test="`friend-chat-${latestAccepted.requestId}`"
            type="button"
            class="primary-action"
            @click="router.push(`/chat/${latestAccepted.conversationId}`)"
          >去聊天</button>
        </article>

        <template v-if="!loading && !error && activeType === 'friend'">
          <article v-for="request in friendRequests" :key="request.id" class="friend-card">
            <div class="msg-icon avatar">{{ request.user.avatarText || request.user.name?.slice(0, 1) }}</div>
            <div class="message-body">
              <strong>{{ request.user.name }}</strong>
              <p>{{ roleLabel(request.user.role) }} · {{ request.user.grade || request.user.school || '身份未填写' }}</p>
              <p v-if="request.message" class="request-message">“{{ request.message }}”</p>
              <small>{{ formatTime(request.createdAt) }}</small>
            </div>
            <div class="friend-actions">
              <button
                :data-test="`friend-accept-${request.id}`"
                type="button"
                class="primary-action"
                :disabled="request.status !== 'pending' || processingIds.has(request.id) || processedRequestIds.has(request.id)"
                @click="acceptRequest(request.id)"
              >接受</button>
              <button
                :data-test="`friend-reject-${request.id}`"
                type="button"
                :disabled="request.status !== 'pending' || processingIds.has(request.id) || processedRequestIds.has(request.id)"
                @click="rejectRequest(request.id)"
              >拒绝</button>
            </div>
          </article>
        </template>

        <template v-if="!loading && !error && activeType !== 'friend'">
          <article v-for="item in items" :key="item.id" :class="{ active: !item.read }">
            <div class="msg-icon">{{ item.actorAvatarText || '知' }}</div>
            <div class="message-body">
              <strong>{{ item.title }}</strong>
              <p>{{ formatTime(item.createdAt) }}</p>
            </div>
            <button
              v-if="!item.read"
              :data-test="`notification-read-${item.id}`"
              class="read-action"
              type="button"
              :disabled="processingIds.has(item.id)"
              @click="markRead(item.id)"
            >标记已读</button>
          </article>
        </template>

        <nav v-if="!loading && !error && total > 0" class="pagination" aria-label="消息分页">
          <button data-test="previous-page" type="button" :disabled="pageNum === 1" @click="changePage(pageNum - 1)">上一页</button>
          <span>{{ pageNum }} / {{ pageCount }}</span>
          <button data-test="next-page" type="button" :disabled="pageNum >= pageCount" @click="changePage(pageNum + 1)">下一页</button>
        </nav>
      </main>

      <aside class="people-panel">
        <section class="identity-card" data-test="current-identity">
          <div class="identity-avatar">{{ auth.user?.avatarText || auth.user?.name?.slice(0, 1) }}</div>
          <div>
            <strong>{{ auth.user?.name }}</strong>
            <p>{{ roleLabel(auth.user?.role) }} · {{ auth.user?.school || '学校未填写' }}</p>
          </div>
        </section>

        <section class="search-card">
          <h3>寻找同好</h3>
          <p v-if="relationshipStatus" class="relationship-status" data-test="relationship-status">{{ relationshipStatus }}</p>
          <form @submit.prevent="findUsers">
            <input v-model="searchKeyword" data-test="user-search-input" placeholder="搜索姓名" />
            <button data-test="user-search-submit" type="button" :disabled="searchLoading" @click="findUsers">
              {{ searchLoading ? '搜索中' : '搜索' }}
            </button>
          </form>
          <div v-for="user in searchResults" :key="user.id" :data-test="`user-result-${user.id}`" class="user-result">
            <div class="identity-avatar small">{{ user.avatarText || user.name?.slice(0, 1) }}</div>
            <div>
              <strong>{{ user.name }}</strong>
              <p>{{ roleLabel(user.role) }} · {{ user.school || user.grade || '信息未填写' }}</p>
            </div>
            <button
              :data-test="`friend-send-${user.id}`"
              type="button"
              :disabled="hasRelationship(user.id) || processingIds.has(user.id)"
              @click="sendRequest(user.id)"
            >{{ relationshipLabel(user.id) }}</button>
          </div>
        </section>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.plain-page {
  margin: -24px -24px -40px;
  min-height: 100vh;
  background: #f2f2f4;
}

.plain-header {
  min-height: 64px;
  padding: 0 24px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-bottom: 1px solid #ddd;
  background: #fff;
}

.plain-header h1 { margin: 0; font-size: 24px; }
.plain-header span { color: var(--muted); font-size: 12px; }

button { cursor: pointer; }
button:disabled { cursor: not-allowed; opacity: .55; }

.plain-header button,
.pagination button,
.friend-actions button,
.search-card button,
.error-state button {
  border: 0;
  border-radius: 999px;
  padding: 9px 16px;
  color: var(--muted);
  background: #f5f5f6;
}

.messages-layout {
  display: grid;
  grid-template-columns: 190px minmax(420px, 680px) minmax(240px, 1fr);
  gap: 14px;
  padding: 16px 14px;
}

.message-cats,
.people-panel section {
  padding: 14px 12px;
  border-radius: 14px;
  background: #fff;
}

.message-cats { min-height: calc(100vh - 96px); }
.message-cats h3, .search-card h3 { margin: 0 0 8px; }

.message-cats > button {
  width: 100%;
  height: 42px;
  border: 0;
  padding: 0 12px;
  border-radius: 12px;
  display: grid;
  grid-template-columns: 24px 1fr 28px;
  align-items: center;
  color: var(--muted);
  background: transparent;
  text-align: left;
}

.message-cats > button.active { color: var(--primary); background: var(--primary-soft); }

.message-cats b,
.message-cats em {
  border-radius: 999px;
  color: #fff;
  background: var(--primary);
  text-align: center;
  font-style: normal;
}

.message-cats em { display: inline-flex; margin-top: 12px; padding: 8px 12px; background: #ff9da7; }
.message-list { display: grid; gap: 10px; align-content: start; }

.message-list article,
.state-card {
  min-height: 80px;
  padding: 18px;
  border-radius: 14px;
  display: grid;
  grid-template-columns: 52px 1fr auto;
  gap: 8px;
  align-items: center;
  background: #fff;
}

.message-list article.active { border: 2px solid var(--primary); }
.state-card { display: block; color: var(--muted); text-align: center; }
.error-state strong { color: #d14b57; }

.msg-icon,
.identity-avatar {
  width: 42px;
  height: 42px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: #ff5ea8;
  background: #ffeaf4;
  font-weight: 700;
}

.message-body p,
.message-body small,
.identity-card p,
.user-result p { margin: 4px 0 0; color: var(--muted); font-size: 13px; }
.request-message { color: #555 !important; }
.read-action { border: 0; color: var(--primary); background: transparent; }
.friend-actions { display: flex; gap: 6px; }
.friend-actions .primary-action, .search-card button { color: #fff; background: var(--primary); }
.accepted-card .primary-action { border: 0; border-radius: 999px; padding: 9px 16px; color: #fff; background: var(--primary); }

.pagination { display: flex; justify-content: center; align-items: center; gap: 10px; padding: 8px; }
.people-panel { display: grid; gap: 14px; align-content: start; }
.identity-card { display: flex; gap: 10px; align-items: center; }

.search-card form { display: flex; gap: 6px; margin-bottom: 12px; }
.search-card input { min-width: 0; flex: 1; border: 1px solid #ddd; border-radius: 999px; padding: 9px 12px; }
.user-result { display: grid; grid-template-columns: 36px 1fr auto; gap: 8px; align-items: center; padding: 10px 0; border-top: 1px solid #eee; }
.identity-avatar.small { width: 34px; height: 34px; }

@media (max-width: 1000px) {
  .messages-layout { grid-template-columns: 180px 1fr; }
  .people-panel { grid-column: 2; }
}

@media (max-width: 680px) {
  .messages-layout { grid-template-columns: 1fr; }
  .message-cats { min-height: auto; }
  .people-panel { grid-column: 1; }
}
</style>
