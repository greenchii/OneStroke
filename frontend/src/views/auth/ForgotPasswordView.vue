<template>
  <div class="forgot-page">
    <section class="card forgot-card">
      <h1 class="page-title">找回密码</h1>
      <p class="muted">这里作为后续找回密码流程的占位页，后端用户系统完成后接入验证码或邮箱重置。</p>
      <el-form label-position="top">
        <el-form-item label="手机号/账号">
          <el-input placeholder="请输入手机号或账号" />
        </el-form-item>
        <el-form-item label="验证码">
          <el-input placeholder="请输入验证码">
            <template #append>获取验证码</template>
          </el-input>
        </el-form-item>
      </el-form>
      <div class="actions">
        <router-link class="ghost-button" to="/login">返回登录</router-link>
        <button class="primary-button">下一步</button>
      </div>
    </section>
  </div>
</template>

<style scoped>
.forgot-page {
  min-height: 100vh;
  display: grid;
  place-items: center;
  background: linear-gradient(160deg, #fdebf7 0%, #eef7ff 55%, #f0e9ff 100%);
}

.forgot-card {
  width: 460px;
  padding: 32px;
}

.forgot-card p {
  margin: 12px 0 24px;
}

.actions {
  display: flex;
  justify-content: flex-end;
  gap: 12px;
}
</style>
