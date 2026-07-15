import http from './http'

export function getOverview() {
  return http.get('/statistics/overview')
}

export function getRecentRecords() {
  return http.get('/practice/records')
}
