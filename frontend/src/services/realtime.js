import { Client } from '@stomp/stompjs'

const queues = ['chat', 'notifications', 'friends']
let activeSession

function unsubscribeAll(session) {
  const subscriptions = session.subscriptions.splice(0)
  for (const subscription of subscriptions) {
    try {
      subscription.unsubscribe()
    } catch {
      // Callback guards still prevent stale delivery if the transport is already closed.
    }
  }
}

function stopSession(session) {
  if (!session?.active) return

  session.active = false
  session.manuallyClosed = true
  if (activeSession === session) activeSession = undefined

  unsubscribeAll(session)
  session.onEvent = undefined
  session.onState = undefined

  try {
    Promise.resolve(session.client.deactivate()).catch(() => {})
  } catch {
    // The session is already invalidated even if the STOMP client cannot deactivate cleanly.
  }
}

export function connectRealtime({ token, onEvent, onState = () => {} }) {
  if (typeof token !== 'string' || token.trim() === '') {
    throw new Error('Realtime token is required')
  }

  stopSession(activeSession)

  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  const client = new Client({
    brokerURL: `${protocol}//${window.location.host}/ws`,
    connectHeaders: { Authorization: `Bearer ${token.trim()}` },
    reconnectDelay: 3000,
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
  })
  const session = {
    active: true,
    manuallyClosed: false,
    client,
    subscriptions: [],
    onEvent,
    onState,
  }
  activeSession = session

  client.onConnect = () => {
    if (!session.active || activeSession !== session) return

    unsubscribeAll(session)
    session.onState?.('connected')
    for (const queue of queues) {
      const subscription = client.subscribe(`/user/queue/${queue}`, (frame) => {
        if (!session.active || activeSession !== session) return
        session.onEvent?.(JSON.parse(frame.body))
      })
      session.subscriptions.push(subscription)
    }
  }

  client.onWebSocketClose = () => {
    if (!session.active || session.manuallyClosed || activeSession !== session) return
    session.onState?.('reconnecting')
  }
  client.activate()

  return () => stopSession(session)
}
