// @vitest-environment jsdom

import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'

const mocks = vi.hoisted(() => ({
  login: vi.fn(), register: vi.fn(), routerPush: vi.fn(),
}))

vi.mock('../../stores/auth', () => ({
  useAuthStore: () => ({ login: mocks.login, register: mocks.register }),
}))
vi.mock('vue-router', () => ({ useRouter: () => ({ push: mocks.routerPush }) }))
vi.mock('element-plus', () => ({ ElMessage: { error: vi.fn() } }))

import LoginView from './LoginView.vue'

function mountLogin() {
  return mount(LoginView, {
    global: {
      stubs: {
        'el-icon': { template: '<i><slot /></i>' },
        'router-link': { template: '<a><slot /></a>' },
      },
    },
  })
}

beforeEach(() => {
  vi.clearAllMocks()
  mocks.login.mockResolvedValue({})
  mocks.register.mockResolvedValue({})
})

describe('LoginView registration role', () => {
  it('registers the selected teacher role', async () => {
    const wrapper = mountLogin()
    await wrapper.get('[data-test="register-mode"]').trigger('click')
    await wrapper.get('[data-test="register-name"]').setValue('王老师')
    await wrapper.get('[data-test="account-input"]').setValue('teacher01')
    await wrapper.get('[data-test="password-input"]').setValue('secret')
    await wrapper.get('[data-test="role-teacher"]').trigger('click')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(mocks.register).toHaveBeenCalledWith({
      account: 'teacher01', password: 'secret', name: '王老师', role: 'teacher',
    })
  })

  it('does not include role in a login payload', async () => {
    const wrapper = mountLogin()
    await wrapper.get('[data-test="account-input"]').setValue('student01')
    await wrapper.get('[data-test="password-input"]').setValue('secret')
    await wrapper.get('form').trigger('submit')
    await flushPromises()

    expect(mocks.login).toHaveBeenCalledWith({ account: 'student01', password: 'secret' })
    expect(mocks.login.mock.calls[0][0]).not.toHaveProperty('role')
  })
})
