import { beforeEach, describe, expect, it } from 'vitest'
import { createPinia, setActivePinia } from 'pinia'
import http from '../api/http'
import { useAuthStore } from './auth'

const values = new Map()

function installStorage() {
  globalThis.localStorage = {
    getItem: (key) => values.get(key) ?? null,
    setItem: (key, value) => values.set(key, String(value)),
    removeItem: (key) => values.delete(key),
  }
}

beforeEach(() => {
  values.clear()
  installStorage()
  setActivePinia(createPinia())
  http.defaults.adapter = async (config) => ({
    data: {
      code: 0,
      message: 'ok',
      data: {
        token: config.url.includes('register') ? 'register-token' : 'login-token',
        user: { id: 1, name: '小明' },
      },
    },
    status: 200,
    statusText: 'OK',
    headers: {},
    config,
    request: {},
  })
})

describe('auth store', () => {
  it('persists a real login response', async () => {
    const auth = useAuthStore()

    await auth.login({ account: 'demo', password: 'secret' })

    expect(auth.token).toBe('login-token')
    expect(auth.user).toEqual({ id: 1, name: '小明' })
    expect(values.get('onestroke_token')).toBe('login-token')
  })

  it('registers and persists the returned session', async () => {
    const auth = useAuthStore()

    await auth.register({ account: 'new', password: 'secret', name: '小明' })

    expect(auth.token).toBe('register-token')
    expect(values.get('onestroke_token')).toBe('register-token')
  })
})
