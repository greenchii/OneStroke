<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { User, Lock } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '../../stores/auth'
import logoUrl from '../../assets/onestroke-logo.png'

const router = useRouter()
const auth = useAuthStore()
const mode = ref('login')
const submitting = ref(false)
const form = reactive({
  account: '',
  password: '',
  name: '',
  role: 'student',
})

async function submit() {
  submitting.value = true
  try {
    const payload = {
      account: form.account,
      password: form.password,
      ...(mode.value === 'register' ? { name: form.name, role: form.role } : {}),
    }
    await auth[mode.value](payload)
    await router.push('/home')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="login-page">
    <section class="login-brand">
      <div class="orb orb-large"></div>
      <img class="brand-logo" :src="logoUrl" alt="一笔一划 logo" />
      <div class="brand-name">一笔一划</div>
      <p>AI书法智能学习平台</p>
      <div class="brand-card">
        <span></span>
        <div>
          <strong>书法课程软件</strong>
          <p>课程、临摹、作品与学习记录一体化</p>
        </div>
      </div>
      <div class="watermark">书</div>
    </section>
    <section class="login-panel">
      <div class="mode-switch">
        <button :class="{ active: mode === 'login' }" @click="mode = 'login'">登录</button>
        <button data-test="register-mode" :class="{ active: mode === 'register' }" @click="mode = 'register'">注册</button>
      </div>
      <h1>{{ mode === 'login' ? '欢迎回来！' : '创建账号' }}</h1>
      <p class="muted">{{ mode === 'login' ? '请输入您的账号信息继续学习' : '注册后即可开始练字计划' }}</p>
      <form class="login-form" @submit.prevent="submit">
        <label v-if="mode === 'register'">
          <el-icon><User /></el-icon>
          <input v-model="form.name" data-test="register-name" placeholder="请输入昵称" />
        </label>
        <div v-if="mode === 'register'" class="role-picker" aria-label="注册身份">
          <button data-test="role-student" type="button" :class="{ active: form.role === 'student' }" @click="form.role = 'student'">学生</button>
          <button data-test="role-teacher" type="button" :class="{ active: form.role === 'teacher' }" @click="form.role = 'teacher'">老师</button>
        </div>
        <label>
          <el-icon><User /></el-icon>
          <input v-model="form.account" data-test="account-input" placeholder="请输入手机号/账号" />
        </label>
        <label>
          <el-icon><Lock /></el-icon>
          <input v-model="form.password" data-test="password-input" type="password" placeholder="请输入密码" />
        </label>
        <div class="login-row">
          <label class="remember">
            <input type="checkbox" checked />
            <span>记住登录状态</span>
          </label>
          <router-link to="/forgot-password">忘记密码?</router-link>
        </div>
        <button class="primary-button" type="submit" :disabled="submitting">
          {{ submitting ? '请稍候...' : (mode === 'login' ? '立即登录' : '立即注册') }}
        </button>
      </form>
      <div class="agreement">注册即代表同意《用户协议》和《隐私政策》</div>
    </section>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100vh;
  display: grid;
  grid-template-columns: 47% 53%;
  background: #fff;
}

.login-brand {
  position: relative;
  overflow: hidden;
  display: grid;
  align-content: center;
  justify-items: center;
  padding: 60px;
  background: linear-gradient(160deg, #fdebf7 0%, #eef7ff 55%, #f0e9ff 100%);
}

.orb {
  position: absolute;
  border-radius: 50%;
}

.orb-large {
  width: 300px;
  height: 300px;
  left: -60px;
  top: -60px;
  background: rgba(205, 187, 255, 0.45);
}

.brand-logo {
  position: relative;
  width: 100px;
  height: 100px;
  margin-top: 82px;
  border-radius: 50%;
  object-fit: cover;
  box-shadow: 0 18px 48px rgba(111, 112, 232, 0.3);
}

.brand-name {
  margin-top: 16px;
  font-size: 42px;
  font-weight: 900;
}

.login-brand > p {
  margin: 18px 0 24px;
  color: #68617a;
  font-size: 18px;
}

.brand-card {
  width: 480px;
  height: 84px;
  padding: 18px 24px;
  display: flex;
  align-items: center;
  gap: 16px;
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.82);
  box-shadow: var(--shadow);
  z-index: 1;
}

.brand-card span {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  background: #eadfff;
}

.brand-card p {
  margin: 2px 0 0;
  color: var(--muted);
}

.watermark {
  position: absolute;
  bottom: 90px;
  left: 70px;
  color: rgba(255, 255, 255, 0.45);
  font-size: 150px;
  font-weight: 900;
}

.login-panel {
  display: grid;
  align-content: center;
  justify-items: center;
  padding: 80px;
}

.mode-switch {
  width: 280px;
  height: 48px;
  padding: 4px;
  display: grid;
  grid-template-columns: 1fr 1fr;
  border-radius: 999px;
  background: var(--primary-faint);
}

.mode-switch button {
  border: 0;
  border-radius: 999px;
  color: var(--muted);
  background: transparent;
  cursor: pointer;
}

.mode-switch button.active {
  color: #fff;
  background: var(--primary);
}

h1 {
  margin: 24px 0 10px;
  font-size: 32px;
}

.login-form {
  width: 520px;
  margin-top: 24px;
  display: grid;
  gap: 18px;
}

.login-form > label {
  height: 56px;
  padding: 0 18px;
  display: flex;
  align-items: center;
  gap: 12px;
  border: 2px solid transparent;
  border-radius: 16px;
  color: #b0a6c6;
  background: var(--primary-faint);
}

.login-form > label:focus-within {
  border-color: var(--primary);
  background: #fff;
}

.role-picker {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.role-picker button {
  height: 44px;
  border: 1px solid var(--primary-soft);
  border-radius: 14px;
  color: var(--muted);
  background: #fff;
  cursor: pointer;
}

.role-picker button.active {
  border-color: var(--primary);
  color: var(--primary);
  background: var(--primary-faint);
}

.login-form input {
  width: 100%;
  border: 0;
  outline: 0;
  background: transparent;
  color: var(--text);
}

.login-row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  color: var(--muted);
  font-size: 14px;
}

.login-row a {
  color: var(--primary);
}

.remember {
  display: inline-flex;
  align-items: center;
  gap: 8px;
}

.remember input {
  width: 16px;
  height: 16px;
  accent-color: var(--primary);
}

.agreement {
  margin-top: 20px;
  color: #aaa0bf;
  font-size: 13px;
}
</style>
