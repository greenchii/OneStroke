import { describe, expect, it } from 'vitest'
import { toRequestError, unwrapResponse } from './http'

describe('unwrapResponse', () => {
  it('returns data from a successful backend envelope', () => {
    expect(unwrapResponse({
      data: { code: 0, message: 'ok', data: { id: 1 } },
    })).toEqual({ id: 1 })
  })

  it('throws the backend message for a failed business response', () => {
    expect(() => unwrapResponse({
      data: { code: 1001, message: '登录失败', data: null },
    })).toThrow('登录失败')
  })
})

describe('request error metadata', () => {
  it('preserves response metadata for retryable AI errors', () => {
    const error = toRequestError({
      response: {
        status: 429,
        data: {
          code: 429,
          message: 'Too many requests',
          data: { retry_after_ms: 2500 },
        },
      },
    })

    expect(error.message).toBe('Too many requests')
    expect(error.status).toBe(429)
    expect(error.code).toBe(429)
    expect(error.retryAfterMs).toBe(2500)
  })
})

describe('toRequestError', () => {
  it('prefers the backend message', () => {
    const error = toRequestError({
      response: { data: { message: '账号或密码错误' } },
    })

    expect(error.message).toBe('账号或密码错误')
  })

  it('uses a connection message when no response exists', () => {
    expect(toRequestError({ request: {} }).message).toContain('后端服务')
  })
})
