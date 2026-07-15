import { beforeEach, describe, expect, it, vi } from 'vitest'

let shop

beforeEach(async () => {
  vi.resetModules()
  shop = await import('./shop')
})

describe('shop mock API', () => {
  it('lists categories and filters products without exposing seed data', async () => {
    const categories = await shop.listShopCategories()
    expect(categories.map((item) => item.key)).toEqual(['brush', 'paper', 'ink', 'inkstone', 'set'])

    const brushes = await shop.listShopProducts('brush')
    expect(brushes).toHaveLength(1)
    expect(brushes[0].name).toBe('狼毫中楷笔')

    brushes[0].name = 'changed'
    expect((await shop.listShopProducts('brush'))[0].name).toBe('狼毫中楷笔')
  })

  it('returns a defensive copy of the shop banner', async () => {
    const banner = await shop.getShopBanner()
    expect(banner.title).toBe('书法必备套装 限时8折')
    banner.title = 'changed'
    expect((await shop.getShopBanner()).title).toBe('书法必备套装 限时8折')
  })

  it('adds duplicate products by increasing their quantity', async () => {
    await shop.addShopCartItem(1)
    const cart = await shop.addShopCartItem(1)

    expect(cart).toHaveLength(1)
    expect(cart[0]).toMatchObject({ productId: 1, quantity: 2 })
    expect(cart[0].product.name).toBe('狼毫中楷笔')
  })

  it('updates quantities and removes lines at zero', async () => {
    await shop.addShopCartItem(2)
    let cart = await shop.updateShopCartItem(2, 3)
    expect(cart[0].quantity).toBe(3)

    cart = await shop.updateShopCartItem(2, 0)
    expect(cart).toEqual([])
  })

  it('rejects unknown products', async () => {
    await expect(shop.addShopCartItem(999)).rejects.toThrow('商品不存在')
  })
})
