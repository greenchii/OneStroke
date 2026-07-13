<script setup>
import { User, Reading, SwitchButton, Setting } from '@element-plus/icons-vue'
</script>

<template>
  <div class="settings-page">
    <aside class="settings-menu">
      <router-link class="back" to="/profile">← 设置</router-link>
      <div class="menu-group">
        <p><el-icon><User /></el-icon>账号与安全</p>
        <button class="active">个人信息 <span>›</span></button>
        <button>账号安全 <span>›</span></button>
        <button>隐私设置 <span>›</span></button>
      </div>
      <div class="menu-group">
        <p><el-icon><Reading /></el-icon>学习偏好</p>
        <button>通知设置 <span>›</span></button>
        <button>字体大小 <span>›</span></button>
      </div>
    </aside>
    <main class="settings-main">
      <section class="profile-card">
        <div class="avatar">明</div>
        <div>
          <h2>王小明</h2>
          <p>五年级　书法学徒 Lv.12</p>
        </div>
        <button><el-icon><Setting /></el-icon> 编辑资料</button>
      </section>
      <h3>个人信息设置</h3>
      <div class="setting-row"><strong>昵称</strong><span>王小明</span></div>
      <div class="setting-row"><strong>年级</strong><span>五年级</span></div>
      <div class="setting-row"><strong>邮箱</strong><span>wang***@example.com</span></div>
      <div class="setting-row"><strong>消息通知</strong><el-switch model-value /></div>
      <button class="logout"><el-icon><SwitchButton /></el-icon>退出登录</button>
    </main>
  </div>
</template>

<style scoped>
.settings-page {
  margin: -24px -24px -40px;
  min-height: 100vh;
  display: grid;
  grid-template-columns: 280px 1fr;
  gap: 14px;
  background: #f2f2f4;
}

.settings-menu {
  padding: 22px 14px;
  background: #fff;
}

.back {
  display: inline-flex;
  margin-bottom: 40px;
  color: var(--text);
  font-size: 22px;
  font-weight: 900;
}

.menu-group {
  margin-bottom: 16px;
}

.menu-group p {
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--muted);
  font-size: 13px;
}

.menu-group button {
  width: 100%;
  height: 48px;
  border: 0;
  padding: 0 16px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: #fff;
  text-align: left;
}

.menu-group button.active {
  color: var(--primary);
  background: var(--primary-soft);
}

.settings-main {
  padding: 78px 0 0;
}

.profile-card,
.setting-row {
  border-radius: 14px;
  background: #fff;
}

.profile-card {
  min-height: 140px;
  padding: 28px 24px;
  display: grid;
  grid-template-columns: 72px 1fr 120px;
  align-items: center;
  gap: 18px;
}

.avatar {
  width: 72px;
  height: 72px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: #fff;
  background: var(--primary);
  font-size: 32px;
  font-weight: 900;
}

.profile-card h2 {
  margin: 0 0 6px;
}

.profile-card p,
.setting-row span {
  color: var(--muted);
}

.profile-card button {
  border: 0;
  border-radius: 999px;
  padding: 10px 14px;
  color: var(--muted);
  background: #f2f2f4;
}

.settings-main h3 {
  margin: 18px 0 10px;
}

.setting-row {
  height: 56px;
  margin-bottom: 12px;
  padding: 0 16px;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.logout {
  width: 100%;
  height: 48px;
  border: 0;
  border-radius: 999px;
  color: #ff4d4f;
  background: #ffe0e0;
}
</style>
