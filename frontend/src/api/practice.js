import http, { rawHttp } from './http'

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

export function createPracticeEvaluation(payload) {
  const formData = new FormData()
  formData.append('image', payload.image)
  formData.append('practice_id', String(payload.practiceId))
  formData.append('target_char', payload.targetChar)
  if (payload.targetStyleId) {
    formData.append('target_style_id', payload.targetStyleId)
  }
  if (payload.courseId) {
    formData.append('course_id', payload.courseId)
  }
  formData.append('canvas_width', String(payload.canvasWidth))
  formData.append('canvas_height', String(payload.canvasHeight))
  if (payload.strokesJson) {
    formData.append('strokes_json', payload.strokesJson)
  }
  return http.post('/v1/practice-evaluations', formData)
}

export function getPracticeEvaluation(taskId) {
  return http.get(`/v1/practice-evaluations/${taskId}`)
}

export async function openPracticeEvaluationAsset(url) {
  const requestUrl = url.startsWith('/api/') ? url.replace(/^\/api\//, '/') : url
  const requestConfig = {
    responseType: 'blob',
  }
  if (!url.startsWith('/api/')) {
    requestConfig.baseURL = ''
  }
  const response = await rawHttp.get(requestUrl, requestConfig)
  const objectUrl = URL.createObjectURL(response.data)
  window.open(objectUrl, '_blank', 'noopener,noreferrer')
  setTimeout(() => URL.revokeObjectURL(objectUrl), 60_000)
}
