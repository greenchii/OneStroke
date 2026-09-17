import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'

const { clients, Client } = vi.hoisted(() => {
  const clients = []
  const Client = vi.fn(function Client(options) {
    const subscriptions = []
    const client = {
      options,
      subscriptions,
      activate: vi.fn(),
      deactivate: vi.fn(() => Promise.resolve()),
      subscribe: vi.fn((destination, handler) => {
        const subscription = { unsubscribe: vi.fn() }
        subscriptions.push({ destination, handler, subscription })
        return subscription
      }),
    }
    clients.push(client)
    return client
  })
  return { clients, Client }
})

vi.mock('@stomp/stompjs', () => ({ Client }))

import { connectRealtime } from './realtime'

describe('connectRealtime', () => {
  let disconnect

  beforeEach(() => {
    vi.clearAllMocks()
    clients.length = 0
    disconnect = undefined
    globalThis.window = {
      location: {
        protocol: 'https:',
        host: 'app.example.test:5173',
      },
    }
  })

  afterEach(() => {
    disconnect?.()
  })

  function connect(options) {
    disconnect = connectRealtime(options)
    return clients.at(-1)
  }

  it('creates and activates a reconnecting STOMP client with the current token', () => {
    const client = connect({ token: 'jwt-token', onEvent: vi.fn() })

    expect(Client).toHaveBeenCalledOnce()
    expect(client.options).toMatchObject({
      brokerURL: 'wss://app.example.test:5173/ws',
      connectHeaders: { Authorization: 'Bearer jwt-token' },
      reconnectDelay: 3000,
      heartbeatIncoming: 10000,
      heartbeatOutgoing: 10000,
    })
    expect(client.activate).toHaveBeenCalledOnce()
  })

  it('subscribes to all user queues and dispatches parsed wire events after connect', () => {
    const onEvent = vi.fn()
    const onState = vi.fn()
    const client = connect({ token: 'jwt-token', onEvent, onState })

    client.onConnect()

    expect(onState).toHaveBeenCalledWith('connected')
    expect(client.subscriptions.map(({ destination }) => destination)).toEqual([
      '/user/queue/chat',
      '/user/queue/notifications',
      '/user/queue/friends',
    ])

    client.subscriptions[0].handler({
      body: JSON.stringify({ type: 'CHAT_MESSAGE_CREATED', payload: { id: 1 }, timestamp: 'now' }),
    })
    expect(onEvent).toHaveBeenCalledWith({
      type: 'CHAT_MESSAGE_CREATED',
      payload: { id: 1 },
      timestamp: 'now',
    })
  })

  it('reports reconnecting after an unexpected WebSocket close', () => {
    const onState = vi.fn()
    const client = connect({ token: 'jwt-token', onEvent: vi.fn(), onState })

    client.onWebSocketClose()

    expect(onState).toHaveBeenCalledWith('reconnecting')
  })

  it('deactivates the previous client and invalidates its callbacks before reconnecting', () => {
    const oldOnEvent = vi.fn()
    const oldOnState = vi.fn()
    const oldClient = connect({ token: 'old-token', onEvent: oldOnEvent, onState: oldOnState })
    oldClient.onConnect()
    const oldMessageHandler = oldClient.subscriptions[0].handler
    oldOnEvent.mockClear()
    oldOnState.mockClear()

    const newOnEvent = vi.fn()
    const newClient = connect({ token: 'new-token', onEvent: newOnEvent })

    expect(oldClient.subscriptions.every(({ subscription }) => subscription.unsubscribe.mock.calls.length === 1)).toBe(true)
    expect(oldClient.deactivate).toHaveBeenCalledOnce()
    expect(newClient.options.connectHeaders.Authorization).toBe('Bearer new-token')
    expect(newClient.activate).toHaveBeenCalledOnce()

    oldClient.onConnect()
    oldClient.onWebSocketClose()
    oldMessageHandler({ body: JSON.stringify({ type: 'STALE_EVENT' }) })
    expect(oldClient.subscribe).toHaveBeenCalledTimes(3)
    expect(oldOnState).not.toHaveBeenCalled()
    expect(oldOnEvent).not.toHaveBeenCalled()
    expect(newOnEvent).not.toHaveBeenCalled()
  })

  it('invalidates callbacks and unsubscribes immediately during async explicit disconnect', () => {
    let finishDeactivation
    const deactivation = new Promise((resolve) => {
      finishDeactivation = resolve
    })
    const onEvent = vi.fn()
    const onState = vi.fn()
    const client = connect({ token: 'jwt-token', onEvent, onState })
    client.onConnect()
    const messageHandler = client.subscriptions[0].handler
    client.deactivate.mockReturnValueOnce(deactivation)
    onEvent.mockClear()
    onState.mockClear()

    disconnect()

    expect(client.subscriptions.every(({ subscription }) => subscription.unsubscribe.mock.calls.length === 1)).toBe(true)
    expect(client.deactivate).toHaveBeenCalledOnce()
    client.onWebSocketClose()
    client.onConnect()
    messageHandler({ body: JSON.stringify({ type: 'STALE_EVENT' }) })
    expect(onState).not.toHaveBeenCalled()
    expect(onEvent).not.toHaveBeenCalled()

    finishDeactivation()
  })

  it.each([undefined, '', '   '])('fails fast without constructing a client for token %j', (token) => {
    expect(() => connectRealtime({ token, onEvent: vi.fn() })).toThrow('Realtime token is required')
    expect(Client).not.toHaveBeenCalled()
  })

  it('uses ws for an http page and allows onState to be omitted', () => {
    window.location.protocol = 'http:'

    const client = connect({ token: 'fresh-token', onEvent: vi.fn() })
    client.onConnect()

    expect(client.options.brokerURL).toBe('ws://app.example.test:5173/ws')
    expect(client.options.connectHeaders.Authorization).toBe('Bearer fresh-token')
  })
})
