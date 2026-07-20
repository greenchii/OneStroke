import http from './http'

function toPageParams({ pageNum, pageSize, ...params } = {}) {
  return { ...params, page: pageNum, size: pageSize }
}

export const listNotifications = (params) => http.get('/notifications', { params: toPageParams(params) })

export const markNotificationRead = (id) => http.put(`/notifications/${id}/read`)

export const markAllNotificationsRead = () => http.put('/notifications/read-all')
