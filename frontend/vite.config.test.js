import { describe, expect, it } from 'vitest'
import config from './vite.config'

describe('Vite development server', () => {
  it('proxies API requests to Spring Boot', () => {
    expect(config.server).toMatchObject({
      host: '127.0.0.1',
      port: 5173,
      proxy: {
        '/api': {
          target: 'http://127.0.0.1:8080',
          changeOrigin: true,
        },
      },
    })
  })
})
