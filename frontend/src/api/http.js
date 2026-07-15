import axios from 'axios'

export function unwrapResponse(response) {
  const envelope = response.data
  if (envelope?.code !== 0) {
    throw new Error(envelope?.message || '请求失败')
  }
  return envelope.data
}

export function toRequestError(error) {
  if (error instanceof Error && !error.response && !error.request) {
    return error
  }

  const message = error.response?.data?.message
    || (error.request ? '无法连接后端服务，请确认 Spring Boot 已启动' : error.message)
    || '请求失败'

  return new Error(message)
}

const http = axios.create({
  baseURL: '/api',
  timeout: 10000,
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('onestroke_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

http.interceptors.response.use(unwrapResponse, (error) => {
  if (error.response?.status === 401) {
    localStorage.removeItem('onestroke_token')
    localStorage.removeItem('onestroke_user')
    if (window.location.pathname !== '/login') {
      window.location.assign('/login')
    }
  }

  return Promise.reject(toRequestError(error))
})

export default http
