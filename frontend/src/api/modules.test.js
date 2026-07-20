import { beforeEach, describe, expect, it } from 'vitest'
import http from './http'
import { getMe, login, register } from './auth'
import { checkin, getCheckinStats, getTodayCheckin } from './checkin'
import { getCourseDetail, listCourses, listLessons } from './course'
import {
  createPracticeRecord,
  getPracticeTips,
  listPracticeRecords,
  updatePracticeRecord,
} from './practice'
import { getOverview, getRecentRecords } from './statistics'
import { deleteWork, listWorks, uploadWork } from './work'
import {
  acceptFriendRequest,
  createFriendRequest,
  listFriendRequests,
  listFriends,
  rejectFriendRequest,
  removeFriend,
  searchUsers,
} from './friend'
import {
  listNotifications,
  markAllNotificationsRead,
  markNotificationRead,
} from './notification'
import {
  listConversations,
  listMessages,
  markConversationRead,
  sendChatMessage,
} from './chat'
import { uploadChatImage } from './file'

let capturedConfig

function responseFor(config) {
  capturedConfig = config
  return Promise.resolve({
    data: { code: 0, message: 'ok', data: { ok: true } },
    status: 200,
    statusText: 'OK',
    headers: {},
    config,
    request: {},
  })
}

function requestBody() {
  return typeof capturedConfig.data === 'string'
    ? JSON.parse(capturedConfig.data)
    : capturedConfig.data
}

beforeEach(() => {
  capturedConfig = undefined
  http.defaults.adapter = responseFor
  globalThis.localStorage = {
    getItem: () => null,
    removeItem: () => {},
  }
})

describe('auth API routes', () => {
  it('maps login, register, and current user requests', async () => {
    await login({ account: 'demo', password: 'secret' })
    expect(capturedConfig).toMatchObject({ method: 'post', url: '/auth/login' })
    expect(requestBody()).toEqual({ account: 'demo', password: 'secret' })

    await register({ account: 'new', password: 'secret', name: '新用户' })
    expect(capturedConfig).toMatchObject({ method: 'post', url: '/auth/register' })
    expect(requestBody()).toEqual({ account: 'new', password: 'secret', name: '新用户' })

    await getMe()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/auth/me' })
  })
})

describe('course API routes', () => {
  it('maps filters, detail, and lesson requests', async () => {
    await listCourses({ keyword: '永', style: '全部', age: '6-12岁' })
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/courses' })
    expect(capturedConfig.params).toEqual({ keyword: '永', age: '6-12岁' })

    await getCourseDetail(3)
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/courses/3' })

    await listLessons(3)
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/courses/3/lessons' })
  })
})

describe('practice API routes', () => {
  it('maps record and tip requests', async () => {
    await listPracticeRecords()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/practice/records' })

    await createPracticeRecord({ title: '永字练习' })
    expect(capturedConfig).toMatchObject({ method: 'post', url: '/practice/records' })
    expect(requestBody()).toEqual({ title: '永字练习' })

    await updatePracticeRecord(9, { title: '更新练习' })
    expect(capturedConfig).toMatchObject({ method: 'put', url: '/practice/records/9' })
    expect(requestBody()).toEqual({ title: '更新练习' })

    await getPracticeTips()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/practice/tips' })
  })
})

describe('work, check-in, and statistics API routes', () => {
  it('maps work requests', async () => {
    await listWorks()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/works' })

    await uploadWork({ title: '作品', image: 'image.jpg' })
    expect(capturedConfig).toMatchObject({ method: 'post', url: '/works' })
    expect(requestBody()).toEqual({ title: '作品', image: 'image.jpg' })

    await deleteWork(5)
    expect(capturedConfig).toMatchObject({ method: 'delete', url: '/works/5' })
  })

  it('maps check-in requests', async () => {
    await getTodayCheckin()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/checkin/today' })

    await checkin({ note: '完成练习' })
    expect(capturedConfig).toMatchObject({ method: 'post', url: '/checkin' })
    expect(requestBody()).toEqual({ note: '完成练习' })

    await getCheckinStats()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/checkin/stats' })
  })

  it('maps overview and recent record requests', async () => {
    await getOverview()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/statistics/overview' })

    await getRecentRecords()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/practice/records' })
  })
})

describe('friend API routes', () => {
  it('maps user search and friend request queries', async () => {
    await searchUsers({ keyword: '王', role: 'teacher', pageNum: 1, pageSize: 10 })
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/users/search' })
    expect(capturedConfig.params).toEqual({ keyword: '王', role: 'teacher', page: 1, size: 10 })

    await listFriendRequests({ type: 'received', status: 'pending', pageNum: 2, pageSize: 20 })
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/friend-requests' })
    expect(capturedConfig.params).toEqual({ type: 'received', status: 'pending', page: 2, size: 20 })
  })

  it('maps friend request mutations and friend list requests', async () => {
    await createFriendRequest({ targetUserId: 12, message: '你好' })
    expect(capturedConfig).toMatchObject({ method: 'post', url: '/friend-requests' })
    expect(requestBody()).toEqual({ targetUserId: 12, message: '你好' })

    await acceptFriendRequest(7)
    expect(capturedConfig).toMatchObject({ method: 'put', url: '/friend-requests/7/accept' })

    await rejectFriendRequest(8)
    expect(capturedConfig).toMatchObject({ method: 'put', url: '/friend-requests/8/reject' })

    await listFriends()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/friends' })

    await removeFriend(9)
    expect(capturedConfig).toMatchObject({ method: 'delete', url: '/friends/9' })
  })
})

describe('notification API routes', () => {
  it('maps notification queries and read mutations', async () => {
    await listNotifications({ type: 'friend', pageNum: 2, pageSize: 10 })
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/notifications' })
    expect(capturedConfig.params).toEqual({ type: 'friend', page: 2, size: 10 })

    await markNotificationRead(4)
    expect(capturedConfig).toMatchObject({ method: 'put', url: '/notifications/4/read' })

    await markAllNotificationsRead()
    expect(capturedConfig).toMatchObject({ method: 'put', url: '/notifications/read-all' })
  })
})

describe('chat and file API routes', () => {
  it('maps conversation queries and message mutations', async () => {
    await listConversations()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/chat/conversations' })

    await listMessages(3, { beforeId: 99, pageSize: 20 })
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/chat/conversations/3/messages' })
    expect(capturedConfig.params).toEqual({ beforeId: 99, pageSize: 20 })

    await sendChatMessage(3, { type: 'text', content: '你好' })
    expect(capturedConfig).toMatchObject({ method: 'post', url: '/chat/conversations/3/messages' })
    expect(requestBody()).toEqual({ type: 'text', content: '你好' })

    await markConversationRead(3)
    expect(capturedConfig).toMatchObject({ method: 'put', url: '/chat/conversations/3/read' })
    expect(requestBody()).toEqual({})

    await markConversationRead(3, { lastReadMessageId: 99 })
    expect(requestBody()).toEqual({ lastReadMessageId: 99 })
  })

  it('uploads a chat image as FormData without a manual content type', async () => {
    const file = new File(['image'], 'chat.png', { type: 'image/png' })

    await uploadChatImage(file)

    expect(capturedConfig).toMatchObject({ method: 'post', url: '/files' })
    expect(capturedConfig.data).toBeInstanceOf(FormData)
    expect(capturedConfig.data.get('file')).toBe(file)
    expect(capturedConfig.data.get('scene')).toBe('chat')
    expect(capturedConfig.headers?.['Content-Type']).not.toContain('multipart/form-data')
  })
})
