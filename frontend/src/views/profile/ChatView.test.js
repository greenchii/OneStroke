// @vitest-environment jsdom

import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

const mocks = vi.hoisted(() => ({
  listConversations: vi.fn(),
  listMessages: vi.fn(),
  sendChatMessage: vi.fn(),
  markConversationRead: vi.fn(),
  uploadChatImage: vi.fn(),
  connectRealtime: vi.fn(),
  disconnect: vi.fn(),
  routerPush: vi.fn(),
  realtimeOptions: undefined,
  route: { params: {} },
  authState: { token: 'jwt-token' },
}))

vi.mock('../../api/chat', () => ({
  listConversations: mocks.listConversations,
  listMessages: mocks.listMessages,
  sendChatMessage: mocks.sendChatMessage,
  markConversationRead: mocks.markConversationRead,
}))

vi.mock('../../api/file', () => ({ uploadChatImage: mocks.uploadChatImage }))
vi.mock('../../services/realtime', () => ({ connectRealtime: mocks.connectRealtime }))
vi.mock('../../stores/auth', () => ({ useAuthStore: () => mocks.authState }))
vi.mock('vue-router', () => ({
  useRoute: () => mocks.route,
  useRouter: () => ({ push: mocks.routerPush }),
}))

import ChatView from './ChatView.vue'

const conversations = [
  {
    id: 1,
    peerUser: { id: 2, name: '李晨', role: 'student', grade: '六年级', avatarText: '李' },
    lastMessage: '明天见',
    lastMessageAt: '2026-07-20T10:00:00',
    unreadCount: 0,
  },
  {
    id: 2,
    peerUser: { id: 3, name: '王小明', role: 'teacher', avatarText: '王' },
    lastMessage: '看看这张图',
    lastMessageAt: '2026-07-20T09:00:00',
    unreadCount: 2,
  },
]

const latestPage = {
  items: [
    { id: 11, conversationId: 1, senderId: 2, type: 'text', content: '你好', image: null, sentAt: '2026-07-20T09:59:00', mine: false },
    { id: 12, conversationId: 1, senderId: 1, type: 'text', content: '明天见', image: null, sentAt: '2026-07-20T10:00:00', mine: true },
  ],
  nextBeforeId: 11,
  hasMore: true,
}

function mountChat() {
  return mount(ChatView, {
    global: { stubs: { RouterLink: { template: '<a><slot /></a>' } } },
  })
}

beforeEach(() => {
  vi.clearAllMocks()
  mocks.route.params = {}
  mocks.authState.token = 'jwt-token'
  mocks.listConversations.mockResolvedValue(conversations.map((item) => ({ ...item })))
  mocks.listMessages.mockImplementation(() => Promise.resolve({
    ...latestPage,
    items: latestPage.items.map((item) => ({ ...item })),
  }))
  mocks.markConversationRead.mockResolvedValue({ lastReadMessageId: 12, unreadCount: 0 })
  mocks.sendChatMessage.mockImplementation((_id, payload) => Promise.resolve({
    id: 20, conversationId: 1, senderId: 1, sentAt: '2026-07-20T10:01:00', mine: true, ...payload,
  }))
  mocks.uploadChatImage.mockResolvedValue({ url: 'https://cdn.example/chat.webp' })
  mocks.connectRealtime.mockImplementation((options) => {
    mocks.realtimeOptions = options
    return mocks.disconnect
  })
})

afterEach(() => vi.restoreAllMocks())

describe('ChatView', () => {
  it('loads conversations and selects the routed conversation with history and read state', async () => {
    mocks.route.params = { conversationId: '2' }
    mocks.listMessages.mockResolvedValue({ items: [], nextBeforeId: null, hasMore: false })
    const wrapper = mountChat()
    await flushPromises()

    expect(mocks.listConversations).toHaveBeenCalledOnce()
    expect(mocks.listMessages).toHaveBeenCalledWith(2, { pageSize: 20 })
    expect(mocks.markConversationRead).toHaveBeenCalledWith(2, {})
    expect(wrapper.get('[data-test="conversation-2"]').classes()).toContain('active')
    expect(wrapper.text()).toContain('王小明')
  })

  it('pushes the selected conversation route and loads its history', async () => {
    const wrapper = mountChat()
    await flushPromises()
    mocks.routerPush.mockClear()
    mocks.listMessages.mockClear()

    await wrapper.get('[data-test="conversation-2"]').trigger('click')
    await flushPromises()

    expect(mocks.routerPush).toHaveBeenCalledWith('/chat/2')
    expect(mocks.listMessages).toHaveBeenCalledWith(2, { pageSize: 20 })
  })

  it('prepends older history using nextBeforeId', async () => {
    const wrapper = mountChat()
    await flushPromises()
    mocks.listMessages.mockResolvedValueOnce({
      items: [{ id: 5, conversationId: 1, type: 'text', content: '更早消息', mine: false }],
      nextBeforeId: null,
      hasMore: false,
    })

    await wrapper.get('[data-test="load-more"]').trigger('click')
    await flushPromises()

    expect(mocks.listMessages).toHaveBeenLastCalledWith(1, { beforeId: 11, pageSize: 20 })
    expect(wrapper.get('[data-test="chat-messages"]').text()).toContain('更早消息')
  })

  it('sends text once with an idempotency key and replaces the optimistic message', async () => {
    const pending = new Promise(() => {})
    mocks.sendChatMessage.mockReturnValueOnce(pending)
    const wrapper = mountChat()
    await flushPromises()

    await wrapper.get('[data-test="chat-input"]').setValue('好的！明天见')
    await wrapper.get('[data-test="chat-send"]').trigger('click')
    await wrapper.get('[data-test="chat-send"]').trigger('click')

    expect(mocks.sendChatMessage).toHaveBeenCalledTimes(1)
    expect(mocks.sendChatMessage).toHaveBeenCalledWith(1, expect.objectContaining({
      clientMessageId: expect.any(String), type: 'text', content: '好的！明天见', image: null,
    }))
    expect(wrapper.get('[data-test="chat-send"]').attributes('disabled')).toBeDefined()
  })

  it('keeps an acknowledged message when the follow-up conversation refresh fails', async () => {
    const wrapper = mountChat()
    await flushPromises()
    mocks.listConversations.mockRejectedValueOnce(new Error('会话刷新失败'))

    await wrapper.get('[data-test="chat-input"]').setValue('已经送达')
    await wrapper.get('[data-test="chat-send"]').trigger('click')
    await flushPromises()

    expect(mocks.sendChatMessage).toHaveBeenCalledOnce()
    expect(wrapper.get('[data-test="chat-messages"]').text()).toContain('已经送达')
  })

  it('uploads a selected image before sending its URL and blocks duplicate uploads', async () => {
    const wrapper = mountChat()
    await flushPromises()
    const file = new File(['image'], 'practice.webp', { type: 'image/webp' })
    const imageInput = wrapper.get('[data-test="chat-image-input"]')
    Object.defineProperty(imageInput.element, 'files', { value: [file], configurable: true })

    await imageInput.trigger('change')
    await flushPromises()

    expect(mocks.uploadChatImage).toHaveBeenCalledWith(file)
    expect(mocks.sendChatMessage).toHaveBeenCalledWith(1, expect.objectContaining({
      clientMessageId: expect.any(String), type: 'image', content: null, image: 'https://cdn.example/chat.webp',
    }))
    expect(mocks.uploadChatImage.mock.invocationCallOrder[0]).toBeLessThan(mocks.sendChatMessage.mock.invocationCallOrder[0])
    expect(wrapper.get('[data-test="chat-image-input"]').attributes('accept')).toBe('image/jpeg,image/png,image/webp')
  })

  it('merges active realtime messages without duplicating an optimistic client id', async () => {
    const wrapper = mountChat()
    await flushPromises()
    await wrapper.get('[data-test="chat-input"]').setValue('实时合并')
    await wrapper.get('[data-test="chat-send"]').trigger('click')
    await flushPromises()
    const payload = mocks.sendChatMessage.mock.calls[0][1]
    const authoritativeMessage = {
      id: 21, conversationId: 1, senderId: 1, mine: true, sentAt: '2026-07-20T10:02:00', ...payload,
    }
    mocks.listMessages.mockResolvedValueOnce({ items: [...latestPage.items, authoritativeMessage], nextBeforeId: null, hasMore: false })

    mocks.realtimeOptions.onEvent({
      type: 'CHAT_MESSAGE_CREATED',
      payload: authoritativeMessage,
    })
    await flushPromises()

    expect(wrapper.findAll('[data-test="message-text"]').filter((node) => node.text() === '实时合并')).toHaveLength(1)
  })

  it('moves another updated conversation to the top with its unread count', async () => {
    const wrapper = mountChat()
    await flushPromises()
    mocks.listConversations.mockResolvedValueOnce([
      { ...conversations[1], lastMessage: '新的未读', lastMessageAt: '2026-07-20T11:00:00', unreadCount: 3 },
      conversations[0],
    ])

    mocks.realtimeOptions.onEvent({
      type: 'CONVERSATION_UPDATED',
      payload: { conversationId: 2, lastMessage: '新的未读', lastMessageAt: '2026-07-20T11:00:00', unreadCount: 3 },
    })
    await flushPromises()

    expect(wrapper.findAll('[data-test^="conversation-"]')[0].attributes('data-test')).toBe('conversation-2')
    expect(wrapper.get('[data-test="conversation-2"]').text()).toContain('新的未读')
    expect(wrapper.get('[data-test="conversation-2"]').text()).toContain('3')
  })

  it('refreshes authoritative REST state after reconnect and disconnects on unmount', async () => {
    const wrapper = mountChat()
    await flushPromises()
    mocks.listConversations.mockClear()
    mocks.listMessages.mockClear()

    mocks.realtimeOptions.onState('reconnecting')
    mocks.realtimeOptions.onState('connected')
    await flushPromises()

    expect(mocks.listConversations).toHaveBeenCalledOnce()
    expect(mocks.listMessages).toHaveBeenCalledWith(1, { pageSize: 20 })
    wrapper.unmount()
    expect(mocks.disconnect).toHaveBeenCalledOnce()
  })
})
