import http from './http'

export function uploadChatImage(file) {
  const body = new FormData()
  body.append('file', file)
  body.append('scene', 'chat')
  return http.post('/files', body)
}
