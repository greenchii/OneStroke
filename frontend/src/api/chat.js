import http from './http'

export const listConversations = () => http.get('/chat/conversations')

export const listMessages = (id, params) => http.get(`/chat/conversations/${id}/messages`, { params })

export const sendChatMessage = (id, payload) => http.post(`/chat/conversations/${id}/messages`, payload)

export const markConversationRead = (id, payload = {}) => http.put(`/chat/conversations/${id}/read`, payload)
