// @vitest-environment jsdom

import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { nextTick } from 'vue'

const mocks = vi.hoisted(() => ({
  listNotifications: vi.fn(),
  markNotificationRead: vi.fn(),
  markAllNotificationsRead: vi.fn(),
  searchUsers: vi.fn(),
  createFriendRequest: vi.fn(),
  listFriendRequests: vi.fn(),
  acceptFriendRequest: vi.fn(),
  rejectFriendRequest: vi.fn(),
  connectRealtime: vi.fn(),
  disconnect: vi.fn(),
  routerPush: vi.fn(),
  realtimeOptions: undefined,
}))

vi.mock('../../api/notification', () => ({
  listNotifications: mocks.listNotifications,
  markNotificationRead: mocks.markNotificationRead,
  markAllNotificationsRead: mocks.markAllNotificationsRead,
}))

vi.mock('../../api/friend', () => ({
  searchUsers: mocks.searchUsers,
  createFriendRequest: mocks.createFriendRequest,
  listFriendRequests: mocks.listFriendRequests,
  acceptFriendRequest: mocks.acceptFriendRequest,
  rejectFriendRequest: mocks.rejectFriendRequest,
}))

vi.mock('../../services/realtime', () => ({
  connectRealtime: mocks.connectRealtime,
}))

vi.mock('../../stores/auth', () => ({
  useAuthStore: () => ({
    token: 'jwt-token',
    user: { id: 1, name: '王老师', role: 'teacher', school: '翰墨书院', avatarText: '王' },
  }),
}))

vi.mock('vue-router', () => ({
  useRouter: () => ({ push: mocks.routerPush }),
}))

vi.mock('element-plus', () => ({
  ElMessage: { success: vi.fn(), error: vi.fn() },
}))

import MessagesView from './MessagesView.vue'

const notificationPage = {
  unreadCount: 1,
  categoryCounts: { all: 2, like: 1, comment: 0, follow: 0, system: 0, friend: 1 },
  total: 11,
  items: [
    {
      id: 5,
      actorUserId: 2,
      actorName: '李晨',
      actorAvatarText: '李',
      type: 'like',
      title: '李晨点赞了你的作品',
      read: false,
      targetType: 'work',
      targetId: 9,
      createdAt: '2026-07-20T09:30:00',
    },
  ],
}

const friendPage = {
  total: 1,
  page: 1,
  size: 10,
  items: [
    {
      id: 7,
      message: '一起练字吧',
      status: 'pending',
      user: { id: 9, name: '赵书生', role: 'student', grade: '六年级', school: '实验小学', avatarText: '赵' },
      createdAt: '2026-07-20T10:00:00',
      updatedAt: '2026-07-20T10:00:00',
    },
  ],
}

function mountMessages() {
  return mount(MessagesView, {
    global: {
      stubs: {
        'el-icon': { template: '<i><slot /></i>' },
      },
    },
  })
}

beforeEach(() => {
  vi.clearAllMocks()
  mocks.listNotifications.mockResolvedValue(notificationPage)
  mocks.listFriendRequests.mockResolvedValue(friendPage)
  mocks.searchUsers.mockResolvedValue({
    total: 1,
    page: 1,
    size: 10,
    items: [{ id: 11, name: '陈墨', role: 'teacher', school: '少年宫', avatarText: '陈' }],
  })
  mocks.markNotificationRead.mockResolvedValue({ updated: 1 })
  mocks.markAllNotificationsRead.mockResolvedValue({ updated: 1 })
  mocks.acceptFriendRequest.mockResolvedValue({ status: 'accepted', conversationId: 42 })
  mocks.rejectFriendRequest.mockResolvedValue({ ...friendPage.items[0], status: 'rejected' })
  mocks.createFriendRequest.mockResolvedValue({ id: 12, status: 'pending' })
  mocks.connectRealtime.mockImplementation((options) => {
    mocks.realtimeOptions = options
    return mocks.disconnect
  })
})

afterEach(() => {
  vi.restoreAllMocks()
})

describe('MessagesView', () => {
  it('loads notifications and shows the signed-in identity', async () => {
    const wrapper = mountMessages()
    await flushPromises()

    expect(mocks.listNotifications).toHaveBeenCalledWith({ type: 'all', pageNum: 1, pageSize: 10 })
    expect(wrapper.text()).toContain('李晨点赞了你的作品')
    expect(wrapper.get('[data-test="current-identity"]').text()).toContain('王老师')
    expect(wrapper.get('[data-test="current-identity"]').text()).toContain('教师')
    expect(wrapper.get('[data-test="unread-count"]').text()).toContain('1')
  })

  it('loads received pending friend requests and accepts one before offering chat', async () => {
    const wrapper = mountMessages()
    await flushPromises()

    await wrapper.get('[data-test="category-friend"]').trigger('click')
    await flushPromises()
    expect(mocks.listFriendRequests).toHaveBeenCalledWith({
      type: 'received', status: 'pending', pageNum: 1, pageSize: 10,
    })
    expect(wrapper.text()).toContain('赵书生')

    mocks.listFriendRequests.mockResolvedValue({ ...friendPage, total: 0, items: [] })
    await wrapper.get('[data-test="friend-accept-7"]').trigger('click')
    await flushPromises()
    expect(mocks.acceptFriendRequest).toHaveBeenCalledWith(7)

    await wrapper.get('[data-test="friend-chat-7"]').trigger('click')
    expect(mocks.routerPush).toHaveBeenCalledWith('/chat/42')
  })

  it('rejects a pending friend request and refreshes the REST list', async () => {
    const wrapper = mountMessages()
    await flushPromises()
    await wrapper.get('[data-test="category-friend"]').trigger('click')
    await flushPromises()
    mocks.listFriendRequests.mockClear()

    await wrapper.get('[data-test="friend-reject-7"]').trigger('click')
    await flushPromises()

    expect(mocks.rejectFriendRequest).toHaveBeenCalledWith(7)
    expect(mocks.listFriendRequests).toHaveBeenCalledWith({
      type: 'received', status: 'pending', pageNum: 1, pageSize: 10,
    })
  })

  it('marks one notification and all notifications read through the API', async () => {
    const wrapper = mountMessages()
    await flushPromises()

    await wrapper.get('[data-test="notification-read-5"]').trigger('click')
    await flushPromises()
    expect(mocks.markNotificationRead).toHaveBeenCalledWith(5)

    await wrapper.get('[data-test="mark-all-read"]').trigger('click')
    await flushPromises()
    expect(mocks.markAllNotificationsRead).toHaveBeenCalledOnce()
    expect(mocks.listNotifications).toHaveBeenLastCalledWith({ type: 'all', pageNum: 1, pageSize: 10 })
  })

  it('searches users, exposes role and school, and sends a friend request', async () => {
    const wrapper = mountMessages()
    await flushPromises()

    await wrapper.get('[data-test="user-search-input"]').setValue('陈墨')
    await wrapper.get('[data-test="user-search-submit"]').trigger('click')
    await flushPromises()
    expect(mocks.searchUsers).toHaveBeenCalledWith({ keyword: '陈墨', pageNum: 1, pageSize: 10 })
    expect(wrapper.get('[data-test="user-result-11"]').text()).toContain('教师')
    expect(wrapper.get('[data-test="user-result-11"]').text()).toContain('少年宫')

    await wrapper.get('[data-test="friend-send-11"]').trigger('click')
    await flushPromises()
    expect(mocks.createFriendRequest).toHaveBeenCalledWith({ targetUserId: 11, message: '' })
    expect(wrapper.get('[data-test="friend-send-11"]').attributes('disabled')).toBeDefined()
  })

  it('shows loading, empty, and error states', async () => {
    let resolveNotifications
    mocks.listNotifications.mockReturnValue(new Promise((resolve) => { resolveNotifications = resolve }))
    const loadingWrapper = mountMessages()
    await nextTick()
    expect(loadingWrapper.get('[data-test="loading-state"]').text()).toContain('加载')
    resolveNotifications({ ...notificationPage, total: 0, items: [] })
    await flushPromises()
    expect(loadingWrapper.get('[data-test="empty-state"]').text()).toContain('暂无消息')
    loadingWrapper.unmount()

    mocks.listNotifications.mockRejectedValue(new Error('通知加载失败'))
    const errorWrapper = mountMessages()
    await flushPromises()
    expect(errorWrapper.get('[data-test="error-state"]').text()).toContain('通知加载失败')
    errorWrapper.unmount()
  })

  it('paginates notifications using the active category', async () => {
    const wrapper = mountMessages()
    await flushPromises()
    await wrapper.get('[data-test="category-like"]').trigger('click')
    await flushPromises()
    mocks.listNotifications.mockClear()

    await wrapper.get('[data-test="next-page"]').trigger('click')
    await flushPromises()
    expect(mocks.listNotifications).toHaveBeenCalledWith({ type: 'like', pageNum: 2, pageSize: 10 })
  })

  it('refreshes authoritative REST state for realtime events and disconnects on unmount', async () => {
    const wrapper = mountMessages()
    await flushPromises()
    expect(mocks.connectRealtime).toHaveBeenCalledWith(expect.objectContaining({ token: 'jwt-token' }))
    mocks.listNotifications.mockClear()
    mocks.listFriendRequests.mockClear()

    mocks.realtimeOptions.onEvent({ type: 'NOTIFICATION_CREATED' })
    mocks.realtimeOptions.onEvent({ type: 'NOTIFICATION_READ' })
    mocks.realtimeOptions.onEvent({ type: 'FRIEND_REQUEST_CREATED' })
    await flushPromises()
    expect(mocks.listNotifications).toHaveBeenCalledTimes(2)
    expect(mocks.listFriendRequests).toHaveBeenCalledWith({
      type: 'received', status: 'pending', pageNum: 1, pageSize: 10,
    })

    wrapper.unmount()
    expect(mocks.disconnect).toHaveBeenCalledOnce()
  })
})
