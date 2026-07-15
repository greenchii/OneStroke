import { shopBanner, shopCategories, shopProducts } from '../mock/shop'

const cart = new Map()
const latency = 20

function wait(value) {
  return new Promise((resolve) => {
    setTimeout(() => resolve(value), latency)
  })
}

function copy(value) {
  return structuredClone(value)
}

function findProduct(productId) {
  const product = shopProducts.find((item) => item.id === Number(productId))
  if (!product) throw new Error('商品不存在')
  return product
}

function cartSnapshot() {
  return [...cart.entries()].map(([productId, quantity]) => ({
    productId,
    quantity,
    product: copy(findProduct(productId)),
  }))
}

export async function listShopCategories() {
  return wait(copy(shopCategories))
}

export async function getShopBanner() {
  return wait(copy(shopBanner))
}

export async function listShopProducts(category = 'all') {
  const products = category === 'all'
    ? shopProducts
    : shopProducts.filter((item) => item.category === category)
  return wait(copy(products))
}

export async function getShopCart() {
  return wait(cartSnapshot())
}

export async function addShopCartItem(productId) {
  const product = findProduct(productId)
  cart.set(product.id, (cart.get(product.id) || 0) + 1)
  return wait(cartSnapshot())
}

export async function updateShopCartItem(productId, quantity) {
  const product = findProduct(productId)
  const nextQuantity = Math.max(0, Number(quantity) || 0)
  if (nextQuantity === 0) cart.delete(product.id)
  else cart.set(product.id, nextQuantity)
  return wait(cartSnapshot())
}

export async function removeShopCartItem(productId) {
  findProduct(productId)
  cart.delete(Number(productId))
  return wait(cartSnapshot())
}
