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

export function deletePracticeRecord(id) {
  return http.delete(`/practice/records/${id}`)
}

export function uploadPracticeImage(file) {
  const formData = new FormData()
  formData.append('file', file)
  return http.post('/files', formData, { params: { scene: 'practice' } })
}
