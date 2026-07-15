<script setup>
import { computed, onMounted, ref } from 'vue'
import {
  Collection,
  Delete,
  Document,
  EditPen,
  Handbag,
  Minus,
  Plus,
  Pouring,
  Star,
} from '@element-plus/icons-vue'
import {
  addShopCartItem,
  getShopBanner,
  getShopCart,
  listShopCategories,
  listShopProducts,
  removeShopCartItem,
  updateShopCartItem,
} from '../../api/shop'

const iconMap = { EditPen, Document, Pouring, Collection, Star }

const categories = ref([])
const products = ref([])
const cart = ref([])
const banner = ref(null)
const activeCategory = ref('all')
const loading = ref(true)
const errorMessage = ref('')
const drawerOpen = ref(false)
const pendingProductId = ref(null)

const cartCount = computed(() => cart.value.reduce((sum, line) => sum + line.quantity, 0))
const cartTotal = computed(() => cart.value.reduce(
  (sum, line) => sum + line.product.price * line.quantity,
  0,
))

async function loadShop() {
  loading.value = true
  errorMessage.value = ''
  try {
    const [categoryItems, productItems, cartItems, bannerItem] = await Promise.all([
      listShopCategories(),
      listShopProducts(activeCategory.value),
      getShopCart(),
      getShopBanner(),
    ])
    categories.value = categoryItems
    products.value = productItems
    cart.value = cartItems
    banner.value = bannerItem
  } catch (error) {
    errorMessage.value = error.message || '商城加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

async function selectCategory(category) {
  activeCategory.value = category
  loading.value = true
  errorMessage.value = ''
  try {
    products.value = await listShopProducts(category)
  } catch (error) {
    errorMessage.value = error.message || '商品加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

async function addToCart(productId) {
  if (pendingProductId.value !== null) return
  pendingProductId.value = productId
  try {
    cart.value = await addShopCartItem(productId)
  } finally {
    pendingProductId.value = null
  }
}

async function changeQuantity(line, quantity) {
  if (pendingProductId.value !== null) return
  pendingProductId.value = line.productId
  try {
    cart.value = await updateShopCartItem(line.productId, quantity)
  } finally {
    pendingProductId.value = null
  }
}

async function removeFromCart(productId) {
  if (pendingProductId.value !== null) return
  pendingProductId.value = productId
  try {
    cart.value = await removeShopCartItem(productId)
  } finally {
    pendingProductId.value = null
  }
}

onMounted(loadShop)
</script>

<template>
  <section class="shop-page">
    <aside class="category-sidebar" aria-label="商品分类">
      <h2>商品分类</h2>
      <div class="category-panel">
        <span class="category-caption">分类</span>
        <button
          v-for="category in categories"
          :key="category.key"
          :data-test="`category-${category.key}`"
          class="category-button"
          :class="{ active: activeCategory === category.key }"
          type="button"
          @click="selectCategory(category.key)"
        >
          <el-icon><component :is="iconMap[category.icon]" /></el-icon>
          <span>{{ category.label }}</span>
        </button>
      </div>
    </aside>

    <main class="shop-content">
      <header class="shop-header">
        <h1 data-test="shop-title">周边商城</h1>
        <button
          class="cart-button"
          data-test="cart-button"
          type="button"
          aria-label="打开购物车"
          @click="drawerOpen = true"
        >
          <el-icon><Handbag /></el-icon>
          <span v-if="cartCount" class="cart-badge" data-test="cart-count">{{ cartCount }}</span>
        </button>
      </header>

      <h2 class="featured-title">精选商品</h2>

      <div v-if="banner" class="shop-banner" :style="{ backgroundImage: `url(${banner.image})` }">
        <div class="shop-banner__copy">
          <strong>{{ banner.title }}</strong>
          <span>{{ banner.subtitle }}</span>
        </div>
      </div>

      <div class="product-toolbar">
        <button data-test="show-all" type="button" @click="selectCategory('all')">查看全部</button>
      </div>

      <div v-if="loading" class="shop-state" aria-live="polite">正在加载精选商品…</div>
      <div v-else-if="errorMessage" class="shop-state shop-state--error">
        <p>{{ errorMessage }}</p>
        <button type="button" @click="loadShop">重新加载</button>
      </div>
      <div v-else-if="!products.length" class="shop-state">
        <p>这个分类暂时没有商品</p>
        <button type="button" @click="selectCategory('all')">查看全部</button>
      </div>
      <div v-else class="product-grid">
        <article
          v-for="product in products"
          :key="product.id"
          class="product-card"
          :class="{ 'product-card--wide': product.size === 'wide' && activeCategory === 'all' }"
          data-test="product-card"
        >
          <img :src="product.image" :alt="product.name" />
          <div class="product-card__body">
            <h3>{{ product.name }}</h3>
            <div class="product-card__footer">
              <strong>{{ product.price }}元</strong>
              <button
                :data-test="`add-product-${product.id}`"
                type="button"
                :aria-label="`将${product.name}加入购物车`"
                :disabled="pendingProductId === product.id"
                @click="addToCart(product.id)"
              >
                <el-icon><Plus /></el-icon>
              </button>
            </div>
          </div>
        </article>
      </div>
    </main>

    <div v-if="drawerOpen" class="cart-overlay" data-test="cart-drawer" @click.self="drawerOpen = false">
      <aside class="cart-drawer" aria-label="购物车">
        <header>
          <div>
            <span>我的购物车</span>
            <small>{{ cartCount }} 件商品</small>
          </div>
          <button type="button" aria-label="关闭购物车" @click="drawerOpen = false">×</button>
        </header>

        <div v-if="!cart.length" class="cart-empty">
          <el-icon><Handbag /></el-icon>
          <p>购物车还是空的</p>
        </div>
        <div v-else class="cart-list">
          <article v-for="line in cart" :key="line.productId" class="cart-line">
            <img :src="line.product.image" :alt="line.product.name" />
            <div class="cart-line__info">
              <strong>{{ line.product.name }}</strong>
              <span>{{ line.product.price }}元</span>
              <div class="quantity-control">
                <button type="button" aria-label="减少数量" @click="changeQuantity(line, line.quantity - 1)">
                  <el-icon><Minus /></el-icon>
                </button>
                <span>{{ line.quantity }}</span>
                <button type="button" aria-label="增加数量" @click="changeQuantity(line, line.quantity + 1)">
                  <el-icon><Plus /></el-icon>
                </button>
              </div>
            </div>
            <button class="remove-button" type="button" aria-label="移除商品" @click="removeFromCart(line.productId)">
              <el-icon><Delete /></el-icon>
            </button>
          </article>
        </div>

        <footer>
          <span>合计</span>
          <strong data-test="cart-total">{{ cartTotal }}元</strong>
        </footer>
      </aside>
    </div>
  </section>
</template>

<style scoped>
.shop-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 190px minmax(0, 1fr);
  color: #211c31;
  background: #f7f5ff;
}

button {
  border: 0;
  font: inherit;
  cursor: pointer;
}

.category-sidebar {
  padding: 18px 12px 28px;
  background: #fff;
  border-right: 1px solid #ece7f5;
}

.category-sidebar h2 {
  margin: 0 0 14px;
  font-size: 18px;
  line-height: 1.2;
  font-weight: 800;
}

.category-panel {
  padding: 12px 10px 18px;
  border: 1px solid #e6e2eb;
}

.category-caption {
  display: block;
  margin-bottom: 8px;
  color: #aaa4b7;
  font-size: 12px;
}

.category-button {
  width: 100%;
  min-height: 48px;
  margin-bottom: 8px;
  padding: 0 14px;
  display: flex;
  align-items: center;
  gap: 12px;
  border-radius: 13px;
  color: #777181;
  background: #fff;
  text-align: left;
  transition: color 0.2s ease, background 0.2s ease, transform 0.2s ease;
}

.category-button:hover {
  color: var(--primary);
  background: #faf8ff;
  transform: translateX(2px);
}

.category-button.active {
  color: var(--primary);
  background: #fff;
  box-shadow: 0 8px 24px rgba(82, 63, 136, 0.08);
}

.category-button .el-icon {
  font-size: 18px;
}

.shop-content {
  min-width: 0;
  padding: 22px 28px 48px;
}

.shop-header {
  min-height: 42px;
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
}

.shop-header h1 {
  margin: 0;
  font-size: 27px;
  line-height: 1.2;
  font-weight: 900;
}

.cart-button {
  position: relative;
  width: 42px;
  height: 42px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  color: #777083;
  background: #fff;
  box-shadow: 0 8px 20px rgba(67, 51, 109, 0.08);
}

.cart-button .el-icon {
  font-size: 21px;
}

.cart-badge {
  position: absolute;
  top: 2px;
  right: 1px;
  min-width: 17px;
  height: 17px;
  padding: 0 4px;
  display: grid;
  place-items: center;
  border: 2px solid #fff;
  border-radius: 999px;
  color: #fff;
  background: #ff8f91;
  font-size: 10px;
  font-weight: 800;
}

.featured-title {
  margin: 4px 0 22px;
  font-size: 21px;
  font-weight: 900;
}

.shop-banner {
  min-height: 120px;
  display: flex;
  align-items: center;
  overflow: hidden;
  border-radius: 19px;
  background-position: center;
  background-size: cover;
}

.shop-banner__copy {
  align-self: stretch;
  width: 52%;
  padding: 0 0 0 32px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  color: #fff;
  background: linear-gradient(90deg, rgba(74, 83, 88, 0.5), rgba(92, 99, 99, 0.16), transparent);
  text-shadow: 0 1px 8px rgba(37, 34, 47, 0.2);
}

.shop-banner__copy strong {
  font-size: 25px;
  line-height: 1.25;
  font-weight: 900;
}

.shop-banner__copy span {
  margin-top: 2px;
  font-size: 13px;
}

.product-toolbar {
  min-height: 54px;
  display: flex;
  align-items: center;
  justify-content: flex-end;
}

.product-toolbar button,
.shop-state button {
  padding: 8px 0;
  color: #9a72f5;
  background: transparent;
  font-weight: 800;
}

.product-grid {
  display: grid;
  grid-template-columns: repeat(6, minmax(0, 1fr));
  gap: 14px;
}

.product-card {
  min-width: 0;
  grid-column: span 2;
  overflow: hidden;
  border-radius: 16px;
  background: #fff;
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.product-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 14px 30px rgba(99, 75, 167, 0.12);
}

.product-card--wide {
  grid-column: span 3;
}

.product-card > img {
  width: 100%;
  height: 120px;
  display: block;
  object-fit: cover;
}

.product-card--wide > img {
  height: 140px;
}

.product-card__body {
  min-height: 80px;
  padding: 10px 12px 9px;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
}

.product-card--wide .product-card__body {
  min-height: 94px;
}

.product-card h3 {
  margin: 0;
  overflow: hidden;
  color: #201c2c;
  font-size: 14px;
  line-height: 1.35;
  font-weight: 800;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.product-card__footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.product-card__footer > strong {
  color: #ff454d;
  font-size: 16px;
  font-weight: 900;
}

.product-card__footer button {
  width: 29px;
  height: 29px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  color: #fff;
  background: #8752f5;
}

.product-card__footer button:disabled {
  opacity: 0.45;
  cursor: wait;
}

.shop-state {
  min-height: 300px;
  display: grid;
  place-items: center;
  align-content: center;
  gap: 8px;
  border-radius: 16px;
  color: #8d859c;
  background: rgba(255, 255, 255, 0.7);
}

.shop-state p {
  margin: 0;
}

.shop-state--error {
  color: #b3545d;
}

.cart-overlay {
  position: fixed;
  inset: 0;
  z-index: 30;
  display: flex;
  justify-content: flex-end;
  background: rgba(31, 25, 44, 0.24);
  backdrop-filter: blur(2px);
}

.cart-drawer {
  width: min(390px, 92vw);
  height: 100%;
  padding: 24px;
  display: flex;
  flex-direction: column;
  background: #fff;
  box-shadow: -16px 0 40px rgba(54, 39, 93, 0.16);
}

.cart-drawer > header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  padding-bottom: 20px;
  border-bottom: 1px solid var(--line);
}

.cart-drawer > header > div {
  display: grid;
  gap: 3px;
}

.cart-drawer > header span {
  font-size: 22px;
  font-weight: 900;
}

.cart-drawer > header small {
  color: var(--muted);
}

.cart-drawer > header button {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  color: #70687d;
  background: var(--primary-soft);
  font-size: 22px;
}

.cart-list {
  flex: 1;
  overflow: auto;
  padding: 12px 0;
}

.cart-line {
  position: relative;
  padding: 12px 28px 12px 0;
  display: grid;
  grid-template-columns: 76px minmax(0, 1fr);
  gap: 12px;
  border-bottom: 1px solid #f0edf5;
}

.cart-line > img {
  width: 76px;
  height: 76px;
  border-radius: 12px;
  object-fit: cover;
}

.cart-line__info {
  min-width: 0;
  display: grid;
  align-content: start;
  gap: 5px;
}

.cart-line__info > span {
  color: #ff454d;
  font-weight: 800;
}

.quantity-control {
  display: flex;
  align-items: center;
  gap: 10px;
}

.quantity-control button {
  width: 25px;
  height: 25px;
  display: grid;
  place-items: center;
  border-radius: 8px;
  color: var(--primary);
  background: var(--primary-soft);
}

.remove-button {
  position: absolute;
  top: 12px;
  right: 0;
  color: #a49baa;
  background: transparent;
}

.cart-empty {
  flex: 1;
  display: grid;
  place-items: center;
  align-content: center;
  gap: 12px;
  color: #9d95a9;
}

.cart-empty .el-icon {
  font-size: 44px;
}

.cart-drawer > footer {
  padding: 18px 0 4px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  border-top: 1px solid var(--line);
}

.cart-drawer > footer strong {
  color: #ff454d;
  font-size: 22px;
}

@media (max-width: 1100px) {
  .shop-page {
    grid-template-columns: 170px minmax(0, 1fr);
  }

  .shop-content {
    padding-inline: 20px;
  }

  .product-card,
  .product-card--wide {
    grid-column: span 3;
  }
}

@media (max-width: 760px) {
  .shop-page {
    display: block;
  }

  .category-sidebar {
    padding-bottom: 12px;
    border-right: 0;
  }

  .category-sidebar h2,
  .category-caption {
    display: none;
  }

  .category-panel {
    display: flex;
    gap: 8px;
    overflow-x: auto;
    padding: 4px;
    border: 0;
  }

  .category-button {
    min-width: 94px;
    margin: 0;
  }

  .shop-content {
    padding: 18px 14px 36px;
  }

  .shop-banner__copy {
    width: 76%;
    padding-left: 18px;
  }

  .shop-banner__copy strong {
    font-size: 19px;
  }

  .product-card,
  .product-card--wide {
    grid-column: 1 / -1;
  }
}
</style>
