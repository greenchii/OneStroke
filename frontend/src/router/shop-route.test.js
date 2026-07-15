import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'

function source(relativePath) {
  return readFileSync(fileURLToPath(new URL(relativePath, import.meta.url)), 'utf8')
}

describe('shop route and navigation', () => {
  it('registers a dedicated shop route', () => {
    const routerSource = source('./index.js')
    expect(routerSource).toContain("path: 'shop'")
    expect(routerSource).toContain("name: 'shop'")
    expect(routerSource).toContain("../views/shop/ShopView.vue")
  })

  it('links the enabled mall navigation item to /shop', () => {
    const layoutSource = source('../layouts/AppLayout.vue')
    expect(layoutSource).toContain("{ label: '商城', path: '/shop', icon: Handbag }")
    expect(layoutSource).not.toContain("{ label: '商城', path: '/settings/about'")
    expect(layoutSource).toContain("route.path.startsWith('/shop')")
  })
})
