import { beforeEach, describe, expect, it } from 'vitest'
import http, { rawHttp } from './http'
import { getMe, login, register } from './auth'
import { checkin, getCheckinStats, getTodayCheckin } from './checkin'
import { getCalligraphyCourseDetail, getCourseDetail, listCalligraphyCourses, listCourses, listLessons } from './course'
import {
  createPracticeRecord,
  createPracticeEvaluation,
  deletePracticeRecord,
  getPracticeTips,
  getPracticeEvaluation,
  listPracticeRecords,
  openPracticeEvaluationAsset,
  uploadPracticeImage,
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
  rawHttp.defaults.adapter = responseFor
  globalThis.URL.createObjectURL = () => 'blob:practice-asset'
  globalThis.URL.revokeObjectURL = () => {}
  globalThis.window = { open: () => null }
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

    await listCalligraphyCourses()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/calligraphy/courses' })

    await getCalligraphyCourseDetail('ouyang_xun_regular_100_beta')
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/calligraphy/courses/ouyang_xun_regular_100_beta' })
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

    await deletePracticeRecord(9)
    expect(capturedConfig).toMatchObject({ method: 'delete', url: '/practice/records/9' })

    await getPracticeTips()
    expect(capturedConfig).toMatchObject({ method: 'get', url: '/practice/tips' })
  })

  it('uploads a practice canvas image as multipart form data', async () => {
    const image = new File(['practice-image'], 'practice.png', { type: 'image/png' })

    await uploadPracticeImage(image)

    expect(capturedConfig).toMatchObject({
      method: 'post',
      url: '/files',
      params: { scene: 'practice' },
    })
    expect(capturedConfig.data).toBeInstanceOf(FormData)
    expect(capturedConfig.data.get('file')).toBe(image)
  })

  it('maps practice evaluation task requests', async () => {
    const image = new File(['practice-image'], 'practice.png', { type: 'image/png' })

    await createPracticeEvaluation({
      image,
      practiceId: 12,
      targetChar: '永',
      targetStyleId: 'zhao_mengfu_kaishu',
      courseId: 'ouyang_xun_regular_100_beta',
      canvasWidth: 1024,
      canvasHeight: 1024,
      strokesJson: '{"strokes":[]}',
    })

    expect(capturedConfig).toMatchObject({
      method: 'post',
      url: '/v1/practice-evaluations',
    })
    expect(capturedConfig.data).toBeInstanceOf(FormData)
    expect(capturedConfig.data.get('image')).toBe(image)
    expect(capturedConfig.data.get('practice_id')).toBe('12')
    expect(capturedConfig.data.get('target_char')).toBe('永')
    expect(capturedConfig.data.get('target_style_id')).toBe('zhao_mengfu_kaishu')
    expect(capturedConfig.data.get('course_id')).toBe('ouyang_xun_regular_100_beta')
    expect(capturedConfig.data.has('reference_id')).toBe(false)
    expect(capturedConfig.data.get('canvas_width')).toBe('1024')
    expect(capturedConfig.data.get('canvas_height')).toBe('1024')
    expect(capturedConfig.data.get('strokes_json')).toBe('{"strokes":[]}')

    await getPracticeEvaluation('eval_20260723_000001')
    expect(capturedConfig).toMatchObject({
      method: 'get',
      url: '/v1/practice-evaluations/eval_20260723_000001',
    })
  })

  it('opens stored analysis uploads without adding the api prefix', async () => {
    await openPracticeEvaluationAsset('/uploads/analysis/overlay.png')

    expect(capturedConfig).toMatchObject({
      method: 'get',
      url: '/uploads/analysis/overlay.png',
      baseURL: '',
      responseType: 'blob',
    })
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

    await markConversationRead(3, { lastMessageId: 99 })
    expect(requestBody()).toEqual({ lastMessageId: 99 })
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
