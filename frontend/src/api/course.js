import http from './http'

const emptyFilterValues = new Set(['', '全部', '不限', '适合年龄', '排序方式'])

function cleanFilters(filters = {}) {
  return Object.fromEntries(
    Object.entries(filters).filter(([, value]) => value != null && !emptyFilterValues.has(String(value).trim())),
  )
}

export function listCourses(filters = {}) {
  return http.get('/courses', { params: cleanFilters(filters) })
}

export function getCourseDetail(id) {
  return http.get(`/courses/${id}`)
}

export function listLessons(courseId) {
  return http.get(`/courses/${courseId}/lessons`)
}

export function listCalligraphyCourses() {
  return http.get('/calligraphy/courses')
}

export function getCalligraphyCourseDetail(courseId) {
  return http.get(`/calligraphy/courses/${courseId}`)
}
