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
  routerReplace: vi.fn(),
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
vi.mock('vue-router', async () => {
  const { reactive } = await vi.importActual('vue')
  mocks.route = reactive(mocks.route)
  return {
    useRoute: () => mocks.route,
    useRouter: () => ({ push: mocks.routerPush, replace: mocks.routerReplace }),
  }
})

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

function deferred() {
  let resolve
  let reject
  const promise = new Promise((resolvePromise, rejectPromise) => {
    resolve = resolvePromise
    reject = rejectPromise
  })
  return { promise, resolve, reject }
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

  it('keeps a pending text operation bound to its original conversation', async () => {
    const request = deferred()
    mocks.sendChatMessage.mockReturnValueOnce(request.promise)
    const wrapper = mountChat()
    await flushPromises()

    await wrapper.get('[data-test="chat-input"]').setValue('发给李晨')
    const sendAction = wrapper.get('[data-test="chat-send"]').trigger('click')
    await Promise.resolve()
    await wrapper.get('[data-test="conversation-2"]').trigger('click')
    await flushPromises()
    request.resolve({
      id: 30, conversationId: 1, clientMessageId: mocks.sendChatMessage.mock.calls[0][1].clientMessageId,
      type: 'text', content: '发给李晨', image: null, mine: true,
    })
    await sendAction
    await flushPromises()

    expect(mocks.sendChatMessage).toHaveBeenCalledWith(1, expect.any(Object))
    expect(wrapper.get('[data-test="conversation-2"]').classes()).toContain('active')
    expect(wrapper.get('[data-test="chat-messages"]').text()).not.toContain('发给李晨')
  })

  it('sends an uploaded image to the conversation active when upload started', async () => {
    const upload = deferred()
    mocks.uploadChatImage.mockReturnValueOnce(upload.promise)
    const wrapper = mountChat()
    await flushPromises()
    const file = new File(['image'], 'slow.webp', { type: 'image/webp' })
    const imageInput = wrapper.get('[data-test="chat-image-input"]')
    Object.defineProperty(imageInput.element, 'files', { value: [file], configurable: true })

    const uploadAction = imageInput.trigger('change')
    await Promise.resolve()
    await wrapper.get('[data-test="conversation-2"]').trigger('click')
    await flushPromises()
    upload.resolve({ url: 'https://cdn.example/slow.webp' })
    await uploadAction
    await flushPromises()

    expect(mocks.sendChatMessage).toHaveBeenCalledWith(1, expect.objectContaining({
      type: 'image', image: 'https://cdn.example/slow.webp',
    }))
    expect(wrapper.get('[data-test="chat-messages"]').find('img[src="https://cdn.example/slow.webp"]').exists()).toBe(false)
  })

  it('merges compensation into paginated and optimistic history without losing either', async () => {
    const send = deferred()
    const wrapper = mountChat()
    await flushPromises()
    mocks.listMessages.mockResolvedValueOnce({
      items: [{ id: 5, conversationId: 1, type: 'text', content: '旧历史', mine: false }],
      nextBeforeId: null,
      hasMore: false,
    })
    await wrapper.get('[data-test="load-more"]').trigger('click')
    await flushPromises()
    mocks.sendChatMessage.mockReturnValueOnce(send.promise)
    await wrapper.get('[data-test="chat-input"]').setValue('待确认消息')
    const sendAction = wrapper.get('[data-test="chat-send"]').trigger('click')
    await Promise.resolve()
    mocks.listMessages.mockResolvedValueOnce({
      items: [{ id: 13, conversationId: 1, type: 'text', content: '实时消息', mine: false, sentAt: '2026-07-20T10:03:00' }],
      nextBeforeId: null,
      hasMore: false,
    })

    mocks.realtimeOptions.onEvent({
      type: 'CHAT_MESSAGE_CREATED',
      payload: { id: 13, conversationId: 1, type: 'text', content: '实时消息', mine: false, sentAt: '2026-07-20T10:03:00' },
    })
    await flushPromises()

    const text = wrapper.get('[data-test="chat-messages"]').text()
    expect(text).toContain('旧历史')
    expect(text).toContain('待确认消息')
    expect(wrapper.findAll('[data-test="message-text"]').filter((node) => node.text() === '实时消息')).toHaveLength(1)

    send.resolve({
      id: 14, conversationId: 1, clientMessageId: mocks.sendChatMessage.mock.calls[0][1].clientMessageId,
      type: 'text', content: '待确认消息', image: null, mine: true,
    })
    await sendAction
  })

  it.each(['prepend-first', 'merge-first'])(
    'keeps pagination and compensation independent when %s completes',
    async (completionOrder) => {
      const prepend = deferred()
      const merge = deferred()
      const wrapper = mountChat()
      await flushPromises()
      mocks.listMessages
        .mockReturnValueOnce(prepend.promise)
        .mockReturnValueOnce(merge.promise)

      const prependAction = wrapper.get('[data-test="load-more"]').trigger('click')
      await Promise.resolve()
      mocks.realtimeOptions.onEvent({
        type: 'CHAT_MESSAGE_CREATED',
        payload: {
          id: 13,
          conversationId: 1,
          type: 'text',
          content: '补偿新消息',
          mine: false,
          sentAt: '2026-07-20T10:03:00',
        },
      })
      await Promise.resolve()

      const prependPage = {
        items: [{ id: 5, conversationId: 1, type: 'text', content: '分页旧历史', mine: false }],
        nextBeforeId: 5,
        hasMore: true,
      }
      const mergePage = {
        items: [{ id: 13, conversationId: 1, type: 'text', content: '补偿新消息', mine: false }],
        nextBeforeId: null,
        hasMore: false,
      }
      if (completionOrder === 'prepend-first') {
        prepend.resolve(prependPage)
        await flushPromises()
        merge.resolve(mergePage)
      } else {
        merge.resolve(mergePage)
        await flushPromises()
        prepend.resolve(prependPage)
      }
      await prependAction
      await flushPromises()

      const history = wrapper.get('[data-test="chat-messages"]').text()
      expect(history).toContain('分页旧历史')
      expect(history).toContain('补偿新消息')
      expect(wrapper.findAll('[data-test="message-text"]').filter((node) => node.text() === '补偿新消息')).toHaveLength(1)
      expect(wrapper.get('[data-test="load-more"]').attributes('disabled')).toBeUndefined()
      expect(wrapper.get('[data-test="load-more"]').text()).toContain('加载更早消息')
    },
  )

  it.each(['event-first', 'replace-first'])(
    'keeps routed snapshot and realtime messages when %s completes',
    async (completionOrder) => {
      const replace = deferred()
      const merge = deferred()
      const wrapper = mountChat()
      await flushPromises()
      mocks.listMessages
        .mockReturnValueOnce(replace.promise)
        .mockReturnValueOnce(merge.promise)

      const switchAction = wrapper.get('[data-test="conversation-2"]').trigger('click')
      await Promise.resolve()
      mocks.realtimeOptions.onEvent({
        type: 'CHAT_MESSAGE_CREATED',
        payload: {
          id: 22,
          conversationId: 2,
          type: 'text',
          content: 'B 实时新消息',
          mine: false,
          sentAt: '2026-07-20T11:02:00',
        },
      })
      await Promise.resolve()

      const replacePage = {
        items: [{ id: 21, conversationId: 2, type: 'text', content: 'B 快照历史', mine: false, sentAt: '2026-07-20T11:01:00' }],
        nextBeforeId: null,
        hasMore: false,
      }
      const mergePage = {
        items: [{ id: 22, conversationId: 2, type: 'text', content: 'B 实时新消息', mine: false, sentAt: '2026-07-20T11:02:00' }],
        nextBeforeId: null,
        hasMore: false,
      }
      if (completionOrder === 'event-first') {
        merge.resolve(mergePage)
        await flushPromises()
        replace.resolve(replacePage)
      } else {
        replace.resolve(replacePage)
        await flushPromises()
        merge.resolve(mergePage)
      }
      await switchAction
      await flushPromises()

      const history = wrapper.get('[data-test="chat-messages"]').text()
      expect(history).toContain('B 快照历史')
      expect(history).toContain('B 实时新消息')
      expect(history).not.toContain('你好')
      expect(wrapper.findAll('[data-test="message-text"]').filter((node) => node.text() === 'B 实时新消息')).toHaveLength(1)
    },
  )

  it('keeps a failed message visible and retries the original payload with the same id', async () => {
    mocks.sendChatMessage
      .mockRejectedValueOnce(new Error('发送失败'))
      .mockImplementationOnce((_id, payload) => Promise.resolve({
        id: 31, conversationId: 1, senderId: 1, sentAt: '2026-07-20T10:03:00', mine: true, ...payload,
      }))
    const wrapper = mountChat()
    await flushPromises()
    await wrapper.get('[data-test="chat-input"]').setValue('需要重试')
    await wrapper.get('[data-test="chat-send"]').trigger('click')
    await flushPromises()

    const firstPayload = mocks.sendChatMessage.mock.calls[0][1]
    const failedBubbleSelector = `[data-client-message-id="${firstPayload.clientMessageId}"]`
    const failedBubble = wrapper.get(failedBubbleSelector)
    expect(failedBubble.text()).toContain('需要重试')
    expect(failedBubble.get('[data-test="message-status"]').text()).toContain('发送失败')
    expect(failedBubble.get('[data-test="message-retry"]').exists()).toBe(true)
    expect(wrapper.get('[data-test="chat-input"]').element.value).toBe('')

    await failedBubble.get('[data-test="message-retry"]').trigger('click')
    await flushPromises()

    expect(mocks.sendChatMessage).toHaveBeenCalledTimes(2)
    expect(mocks.sendChatMessage.mock.calls[1][0]).toBe(1)
    expect(mocks.sendChatMessage.mock.calls[1][1]).toEqual(firstPayload)
    const sentBubble = wrapper.get(failedBubbleSelector)
    expect(sentBubble.find('[data-test="message-retry"]').exists()).toBe(false)
    expect(sentBubble.get('[data-test="message-status"]').text()).toContain('已发送')
    expect(wrapper.find('[data-test="chat-error"]').exists()).toBe(false)
  })

  it('uses a new id when edited content is sent as a new message', async () => {
    mocks.sendChatMessage.mockRejectedValueOnce(new Error('发送失败'))
    const wrapper = mountChat()
    await flushPromises()

    await wrapper.get('[data-test="chat-input"]').setValue('原内容')
    await wrapper.get('[data-test="chat-send"]').trigger('click')
    await flushPromises()
    const failedPayload = mocks.sendChatMessage.mock.calls[0][1]

    await wrapper.get('[data-test="chat-input"]').setValue('修改后的内容')
    await wrapper.get('[data-test="chat-send"]').trigger('click')
    await flushPromises()
    const editedPayload = mocks.sendChatMessage.mock.calls[1][1]

    expect(editedPayload.content).toBe('修改后的内容')
    expect(editedPayload.clientMessageId).not.toBe(failedPayload.clientMessageId)
    expect(wrapper.get(`[data-client-message-id="${failedPayload.clientMessageId}"]`).text()).toContain('原内容')
    expect(wrapper.get(`[data-client-message-id="${editedPayload.clientMessageId}"]`).text()).toContain('修改后的内容')
  })

  it('shows a clear message-id conflict without removing the failed message', async () => {
    mocks.sendChatMessage.mockRejectedValueOnce(Object.assign(new Error('Message idempotency conflict'), {
      status: 409,
    }))
    const wrapper = mountChat()
    await flushPromises()

    await wrapper.get('[data-test="chat-input"]').setValue('冲突内容')
    await wrapper.get('[data-test="chat-send"]').trigger('click')
    await flushPromises()

    const payload = mocks.sendChatMessage.mock.calls[0][1]
    const failedBubble = wrapper.get(`[data-client-message-id="${payload.clientMessageId}"]`)
    expect(failedBubble.text()).toContain('冲突内容')
    expect(failedBubble.get('[data-test="message-status"]').text()).toContain('消息编号冲突，请修改内容后重新发送')
    expect(wrapper.get('[data-test="chat-error"]').text()).toContain('消息编号冲突，请修改内容后重新发送')
  })

  it.each([
    [{}, '缺失'],
    [{ url: 'javascript:alert(1)' }, '非法'],
  ])('rejects an upload result with a %s URL before sending', async (uploaded) => {
    mocks.uploadChatImage.mockResolvedValueOnce(uploaded)
    const wrapper = mountChat()
    await flushPromises()
    const file = new File(['image'], 'invalid.webp', { type: 'image/webp' })
    const imageInput = wrapper.get('[data-test="chat-image-input"]')
    Object.defineProperty(imageInput.element, 'files', { value: [file], configurable: true })

    await imageInput.trigger('change')
    await flushPromises()

    expect(mocks.sendChatMessage).not.toHaveBeenCalled()
    expect(wrapper.get('[data-test="chat-error"]').text()).toContain('图片')
  })

  it('does not continue mounted work after unmounting before the initial request resolves', async () => {
    const conversationsRequest = deferred()
    mocks.listConversations.mockReturnValueOnce(conversationsRequest.promise)
    const wrapper = mountChat()
    wrapper.unmount()
    conversationsRequest.resolve(conversations)
    await flushPromises()

    expect(mocks.listMessages).not.toHaveBeenCalled()
    expect(mocks.markConversationRead).not.toHaveBeenCalled()
    expect(mocks.connectRealtime).not.toHaveBeenCalled()
    expect(mocks.routerReplace).not.toHaveBeenCalled()
  })

  it('shows initial request and missing-token errors without an active conversation', async () => {
    mocks.authState.token = '   '
    mocks.listConversations.mockRejectedValueOnce(new Error('会话加载失败'))
    const wrapper = mountChat()
    await flushPromises()

    expect(mocks.connectRealtime).not.toHaveBeenCalled()
    expect(wrapper.text()).toContain('会话加载失败')
    expect(wrapper.text()).toContain('请先登录')
  })

  it('normalizes an invalid initial route and a later removed parameter', async () => {
    mocks.route.params = { conversationId: '999' }
    const wrapper = mountChat()
    await flushPromises()

    expect(wrapper.get('[data-test="conversation-1"]').classes()).toContain('active')
    expect(mocks.routerReplace).toHaveBeenCalledWith('/chat/1')
    mocks.routerReplace.mockClear()

    mocks.route.params = {}
    await flushPromises()
    expect(mocks.routerReplace).toHaveBeenCalledWith('/chat/1')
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

  it.each(['http-first', 'event-first'])(
    'merges an optimistic message with HTTP and realtime delivery when %s completes',
    async (completionOrder) => {
      const request = deferred()
      mocks.sendChatMessage.mockReturnValueOnce(request.promise)
      const wrapper = mountChat()
      await flushPromises()
      await wrapper.get('[data-test="chat-input"]').setValue('实时合并')
      const sendAction = wrapper.get('[data-test="chat-send"]').trigger('click')
      await Promise.resolve()
      const payload = mocks.sendChatMessage.mock.calls[0][1]
      const authoritativeMessage = {
        id: 21, conversationId: 1, senderId: 1, mine: true, sentAt: '2026-07-20T10:02:00', ...payload,
      }
      mocks.listMessages.mockResolvedValueOnce({ items: [...latestPage.items, authoritativeMessage], nextBeforeId: null, hasMore: false })

      const deliverEvent = () => mocks.realtimeOptions.onEvent({
        type: 'CHAT_MESSAGE_CREATED',
        payload: authoritativeMessage,
      })
      if (completionOrder === 'http-first') {
        request.resolve(authoritativeMessage)
        await sendAction
        deliverEvent()
      } else {
        deliverEvent()
        await flushPromises()
        request.resolve(authoritativeMessage)
        await sendAction
      }
      await flushPromises()

      expect(wrapper.findAll('[data-test="message-text"]').filter((node) => node.text() === '实时合并')).toHaveLength(1)
      const bubble = wrapper.get(`[data-client-message-id="${payload.clientMessageId}"]`)
      expect(bubble.get('[data-test="message-status"]').text()).toContain('已发送')
      expect(bubble.find('[data-test="message-retry"]').exists()).toBe(false)
    },
  )

  it('keeps realtime confirmation authoritative when the HTTP request later times out', async () => {
    const request = deferred()
    mocks.sendChatMessage.mockReturnValueOnce(request.promise)
    const wrapper = mountChat()
    await flushPromises()

    await wrapper.get('[data-test="chat-input"]').setValue('服务端已收到')
    const sendAction = wrapper.get('[data-test="chat-send"]').trigger('click')
    await Promise.resolve()
    const payload = mocks.sendChatMessage.mock.calls[0][1]
    const authoritativeMessage = {
      id: 22, conversationId: 1, senderId: 1, mine: true, sentAt: '2026-07-20T10:03:00', ...payload,
    }
    mocks.listMessages.mockResolvedValueOnce({ items: [...latestPage.items, authoritativeMessage], nextBeforeId: null, hasMore: false })

    mocks.realtimeOptions.onEvent({ type: 'CHAT_MESSAGE_CREATED', payload: authoritativeMessage })
    await flushPromises()
    request.reject(new Error('请求超时'))
    await sendAction
    await flushPromises()

    expect(wrapper.findAll('[data-test="message-text"]').filter((node) => node.text() === '服务端已收到')).toHaveLength(1)
    const bubble = wrapper.get(`[data-client-message-id="${payload.clientMessageId}"]`)
    expect(bubble.get('[data-test="message-status"]').text()).toContain('已发送')
    expect(bubble.find('[data-test="message-retry"]').exists()).toBe(false)
    expect(wrapper.find('[data-test="chat-error"]').exists()).toBe(false)
  })

  it('clears an HTTP failure when realtime delivery confirms the same message later', async () => {
    mocks.sendChatMessage.mockRejectedValueOnce(new Error('请求超时'))
    const wrapper = mountChat()
    await flushPromises()

    await wrapper.get('[data-test="chat-input"]').setValue('迟到的确认')
    await wrapper.get('[data-test="chat-send"]').trigger('click')
    await flushPromises()
    const payload = mocks.sendChatMessage.mock.calls[0][1]
    const authoritativeMessage = {
      id: 23, conversationId: 1, senderId: 1, mine: true, sentAt: '2026-07-20T10:04:00', ...payload,
    }
    mocks.listMessages.mockResolvedValueOnce({ items: [...latestPage.items, authoritativeMessage], nextBeforeId: null, hasMore: false })

    mocks.realtimeOptions.onEvent({ type: 'CHAT_MESSAGE_CREATED', payload: authoritativeMessage })
    await flushPromises()

    const bubble = wrapper.get(`[data-client-message-id="${payload.clientMessageId}"]`)
    expect(bubble.get('[data-test="message-status"]').text()).toContain('已发送')
    expect(bubble.find('[data-test="message-retry"]').exists()).toBe(false)
    expect(wrapper.find('[data-test="chat-error"]').exists()).toBe(false)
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
