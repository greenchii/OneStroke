import { defineStore } from 'pinia'
import { login as mockLogin, getMe } from '../api/auth'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('onestroke_token') || '',
    user: JSON.parse(localStorage.getItem('onestroke_user') || 'null'),
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.token),
  },
  actions: {
    async login(payload) {
      const result = await mockLogin(payload)
      this.token = result.token
      this.user = result.user
      localStorage.setItem('onestroke_token', result.token)
      localStorage.setItem('onestroke_user', JSON.stringify(result.user))
      return result
    },
    async hydrate() {
      if (!this.user && this.token) {
        this.user = await getMe()
      }
    },
    logout() {
      this.token = ''
      this.user = null
      localStorage.removeItem('onestroke_token')
      localStorage.removeItem('onestroke_user')
    },
  },
})
