import http from './http'

export function listPracticeRecords() {
  return http.get('/practice/records')
}

export function getPracticeTips() {
  return http.get('/practice/tips')
}

export function createPracticeRecord(payload) {
  return http.post('/practice/records', payload)
}

export function updatePracticeRecord(id, payload) {
  return http.put(`/practice/records/${id}`, payload)
}
