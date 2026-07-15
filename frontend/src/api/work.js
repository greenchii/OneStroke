import http from './http'

export function listWorks() {
  return http.get('/works')
}

export function uploadWork(payload) {
  return http.post('/works', payload)
}

export function deleteWork(id) {
  return http.delete(`/works/${id}`)
}
