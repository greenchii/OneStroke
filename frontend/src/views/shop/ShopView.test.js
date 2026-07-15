// @vitest-environment jsdom

import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

let ShopView

async function settle() {
  await vi.runAllTimersAsync()
  await flushPromises()
}

beforeEach(async () => {
  vi.useFakeTimers()
  vi.resetModules()
  ShopView = (await import('./ShopView.vue')).default
})

afterEach(() => {
  vi.useRealTimers()
})

function mountShop() {
  return mount(ShopView, {
    global: {
      stubs: {
        'el-icon': { template: '<i><slot /></i>' },
      },
    },
  })
}

describe('ShopView', () => {
  it('loads the featured shop products', async () => {
    const wrapper = mountShop()
    await settle()

    expect(wrapper.get('[data-test="shop-title"]').text()).toBe('周边商城')
    expect(wrapper.findAll('[data-test="product-card"]')).toHaveLength(5)
    expect(wrapper.text()).toContain('狼毫中楷笔')
    expect(wrapper.text()).toContain('128元')
  })

  it('filters by category and restores all products', async () => {
    const wrapper = mountShop()
    await settle()

    await wrapper.get('[data-test="category-brush"]').trigger('click')
    await settle()
    expect(wrapper.findAll('[data-test="product-card"]')).toHaveLength(1)
    expect(wrapper.text()).toContain('狼毫中楷笔')

    await wrapper.get('[data-test="show-all"]').trigger('click')
    await settle()
    expect(wrapper.findAll('[data-test="product-card"]')).toHaveLength(5)
  })

  it('adds a product and opens a cart drawer with the updated badge', async () => {
    const wrapper = mountShop()
    await settle()

    await wrapper.get('[data-test="add-product-1"]').trigger('click')
    await settle()
    expect(wrapper.get('[data-test="cart-count"]').text()).toBe('1')

    await wrapper.get('[data-test="cart-button"]').trigger('click')
    expect(wrapper.get('[data-test="cart-drawer"]').isVisible()).toBe(true)
    expect(wrapper.get('[data-test="cart-drawer"]').text()).toContain('狼毫中楷笔')
    expect(wrapper.get('[data-test="cart-total"]').text()).toContain('28元')
  })

  it('defines the reference layout and responsive design contracts', () => {
    const shopSource = readFileSync(resolve(process.cwd(), 'src/views/shop/ShopView.vue'), 'utf8')
    const layoutSource = readFileSync(resolve(process.cwd(), 'src/layouts/AppLayout.vue'), 'utf8')

    for (const className of ['category-sidebar', 'shop-banner', 'product-grid', 'product-card', 'cart-drawer']) {
      expect(shopSource).toContain(`.${className}`)
    }
    expect(shopSource).toContain('@media (max-width: 1100px)')
    expect(shopSource).toContain('@media (max-width: 760px)')
    expect(layoutSource).toContain('route.meta.shopLayout')
    expect(layoutSource).toContain('shop-layout')
  })
})
