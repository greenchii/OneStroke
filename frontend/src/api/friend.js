import http from './http'

function toPageParams({ pageNum, pageSize, ...params } = {}) {
  return { ...params, page: pageNum, size: pageSize }
}

export const searchUsers = (params) => http.get('/users/search', { params: toPageParams(params) })

export const createFriendRequest = (payload) => http.post('/friend-requests', payload)

export const listFriendRequests = (params) => http.get('/friend-requests', { params: toPageParams(params) })

export const acceptFriendRequest = (id) => http.put(`/friend-requests/${id}/accept`)

export const rejectFriendRequest = (id) => http.put(`/friend-requests/${id}/reject`)

export const listFriends = () => http.get('/friends')

export const removeFriend = (friendUserId) => http.delete(`/friends/${friendUserId}`)
