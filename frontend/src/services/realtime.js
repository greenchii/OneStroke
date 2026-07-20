import { Client } from '@stomp/stompjs'

const queues = ['chat', 'notifications', 'friends']

export function connectRealtime({ token, onEvent, onState = () => {} }) {
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  const client = new Client({
    brokerURL: `${protocol}//${window.location.host}/ws`,
    connectHeaders: { Authorization: `Bearer ${token}` },
    reconnectDelay: 3000,
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
  })

  client.onConnect = () => {
    onState('connected')
    for (const queue of queues) {
      client.subscribe(`/user/queue/${queue}`, (frame) => onEvent(JSON.parse(frame.body)))
    }
  }

  client.onWebSocketClose = () => onState('reconnecting')
  client.activate()

  return () => client.deactivate()
}
