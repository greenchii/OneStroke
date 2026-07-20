import { beforeEach, describe, expect, it, vi } from 'vitest'

const { client, Client } = vi.hoisted(() => {
  const client = {
    activate: vi.fn(),
    deactivate: vi.fn(),
    subscribe: vi.fn(),
  }
  const Client = vi.fn(function Client(options) {
    client.options = options
    return client
  })
  return { client, Client }
})

vi.mock('@stomp/stompjs', () => ({ Client }))

import { connectRealtime } from './realtime'

describe('connectRealtime', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    delete client.onConnect
    delete client.onWebSocketClose
    client.options = undefined
    globalThis.window = {
      location: {
        protocol: 'https:',
        host: 'app.example.test:5173',
      },
    }
  })

  it('creates and activates a reconnecting STOMP client with the current token', () => {
    connectRealtime({ token: 'jwt-token', onEvent: vi.fn() })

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
    connectRealtime({ token: 'jwt-token', onEvent, onState })

    client.onConnect()

    expect(onState).toHaveBeenCalledWith('connected')
    expect(client.subscribe.mock.calls.map(([destination]) => destination)).toEqual([
      '/user/queue/chat',
      '/user/queue/notifications',
      '/user/queue/friends',
    ])

    const chatHandler = client.subscribe.mock.calls[0][1]
    chatHandler({ body: JSON.stringify({ type: 'CHAT_MESSAGE_CREATED', payload: { id: 1 }, timestamp: 'now' }) })
    expect(onEvent).toHaveBeenCalledWith({
      type: 'CHAT_MESSAGE_CREATED',
      payload: { id: 1 },
      timestamp: 'now',
    })
  })

  it('reports reconnecting after a WebSocket close', () => {
    const onState = vi.fn()
    connectRealtime({ token: 'jwt-token', onEvent: vi.fn(), onState })

    client.onWebSocketClose()

    expect(onState).toHaveBeenCalledWith('reconnecting')
  })

  it('deactivates the client when the returned cleanup runs', () => {
    const disconnect = connectRealtime({ token: 'jwt-token', onEvent: vi.fn() })

    disconnect()

    expect(client.deactivate).toHaveBeenCalledOnce()
  })

  it('uses ws for an http page and allows onState to be omitted', () => {
    window.location.protocol = 'http:'

    connectRealtime({ token: 'fresh-token', onEvent: vi.fn() })
    client.onConnect()

    expect(client.options.brokerURL).toBe('ws://app.example.test:5173/ws')
    expect(client.options.connectHeaders.Authorization).toBe('Bearer fresh-token')
  })
})
