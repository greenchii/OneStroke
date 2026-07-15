import http from './http'

export function getTodayCheckin() {
  return http.get('/checkin/today')
}

export function checkin(payload = {}) {
  return http.post('/checkin', payload)
}

export function getCheckinStats() {
  return http.get('/checkin/stats')
}
