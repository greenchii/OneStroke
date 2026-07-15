<script setup>
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import {
  House,
  Reading,
  EditPen,
  UserFilled,
  ChatDotRound,
  Handbag,
  Picture,
} from '@element-plus/icons-vue'

const route = useRoute()
const router = useRouter()

const navItems = [
  { label: '首页', path: '/home', icon: House },
  { label: '课程', path: '/courses', icon: Reading },
  { label: '练习', path: '/notebook', icon: EditPen },
  { label: '社区', path: '/community', icon: ChatDotRound },
  { label: '作品', path: '/works', icon: Picture },
  { label: '商城', path: '/shop', icon: Handbag },
  { label: '我的', path: '/profile', icon: UserFilled },
]

const activePath = computed(() => {
  if (route.path.startsWith('/courses')) return '/courses'
  if (route.path.startsWith('/practice') || route.path.startsWith('/notebook')) return '/notebook'
  if (route.path.startsWith('/works')) return '/works'
  if (route.path.startsWith('/shop')) return '/shop'
  return route.path
})

const usesShopLayout = computed(() => route.meta.shopLayout === true)

function go(item) {
  router.push(item.path)
}
</script>

<template>
  <div class="app-shell">
    <aside class="sidebar">
      <button class="brand-mark" aria-label="进入我的主页" @click="router.push('/profile')">明</button>
      <button
        v-for="item in navItems"
        :key="item.label"
        class="nav-button"
        :class="{ active: activePath === item.path, muted: item.disabled }"
        @click="go(item)"
      >
        <el-icon><component :is="item.icon" /></el-icon>
        <span>{{ item.label }}</span>
      </button>
    </aside>
    <main class="app-main" :class="{ 'shop-layout': usesShopLayout }">
      <router-view />
    </main>
  </div>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 88px 1fr;
  background: var(--bg);
}

.sidebar {
  position: sticky;
  top: 0;
  height: 100vh;
  padding: 16px 12px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  align-items: center;
  background: #fff;
  border-right: 1px solid var(--line);
}

.brand-mark {
  width: 54px;
  height: 54px;
  border: 0;
  margin-bottom: 8px;
  border-radius: 16px;
  color: #fff;
  background: linear-gradient(135deg, #a881ff, #7b62ee);
  font-size: 22px;
  font-weight: 900;
  cursor: pointer;
}

.nav-button {
  width: 64px;
  height: 64px;
  border: 0;
  border-radius: 18px;
  display: grid;
  place-items: center;
  gap: 3px;
  color: #9b91b7;
  background: transparent;
  cursor: pointer;
}

.nav-button span {
  font-size: 12px;
}

.nav-button .el-icon {
  font-size: 22px;
}

.nav-button.active {
  color: var(--primary);
  background: var(--primary-soft);
}

.nav-button.muted {
  opacity: 0.65;
}

.app-main {
  min-width: 0;
  padding: 24px 24px 40px;
}

.app-main.shop-layout {
  padding: 0;
}
</style>
