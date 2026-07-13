<template>
  <div class="about-page">
    <div class="card about-card">
      <h1 class="page-title">隐私权限与关于我们</h1>
      <p>一笔一划 Web MVP 当前聚焦课程学习、临摹练习、练字记录、作品展示和学习数据概览。</p>
      <p>商城、消息、聊天、作业批改等设计稿页面已保留入口，将在后续迭代中实现。</p>
      <router-link class="primary-button" to="/home">返回首页</router-link>
    </div>
  </div>
</template>

<style scoped>
.about-page {
  min-height: 70vh;
  display: grid;
  place-items: center;
}

.about-card {
  width: 640px;
  padding: 36px;
  display: grid;
  gap: 16px;
}

.primary-button {
  width: 140px;
  text-align: center;
}
</style>
