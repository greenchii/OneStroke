// @vitest-environment jsdom

import { mount } from '@vue/test-utils'
import { describe, expect, it } from 'vitest'
import ContentState from './ContentState.vue'

describe('ContentState', () => {
  it('renders an empty state and emits its primary action', async () => {
    const wrapper = mount(ContentState, {
      props: {
        status: 'empty',
        icon: 'span',
        title: '还没有作品',
        description: '上传你的第一幅书法作品',
        actionText: '上传第一幅作品',
      },
    })

    expect(wrapper.text()).toContain('还没有作品')
    expect(wrapper.text()).toContain('上传你的第一幅书法作品')
    await wrapper.get('button').trigger('click')
    expect(wrapper.emitted('action')).toHaveLength(1)
  })

  it('renders an error state and emits retry', async () => {
    const wrapper = mount(ContentState, {
      props: {
        status: 'error',
        icon: 'span',
        title: '作品加载失败',
        description: '连接服务时遇到问题',
        actionText: '重新加载',
      },
    })

    expect(wrapper.classes()).toContain('is-error')
    await wrapper.get('button').trigger('click')
    expect(wrapper.emitted('action')).toHaveLength(1)
  })

  it('renders loading without an action button', () => {
    const wrapper = mount(ContentState, {
      props: { status: 'loading' },
    })

    expect(wrapper.text()).toContain('正在加载')
    expect(wrapper.find('button').exists()).toBe(false)
  })
})
