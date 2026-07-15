import { defineStore } from 'pinia'
import { getMe, login, register } from '../api/auth'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('onestroke_token') || '',
    user: JSON.parse(localStorage.getItem('onestroke_user') || 'null'),
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.token),
  },
  actions: {
    persistSession(result) {
      this.token = result.token
      this.user = result.user
      localStorage.setItem('onestroke_token', result.token)
      localStorage.setItem('onestroke_user', JSON.stringify(result.user))
      return result
    },
    async login(payload) {
      return this.persistSession(await login(payload))
    },
    async register(payload) {
      return this.persistSession(await register(payload))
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
