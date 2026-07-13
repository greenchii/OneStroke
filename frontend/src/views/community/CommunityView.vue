<script setup>
import { posts, topics } from '../../mock/community'
import { ChatDotRound, Share, Star } from '@element-plus/icons-vue'
</script>

<template>
  <div class="community-page">
    <header class="community-top">
      <h1 class="page-title">书法交流社区</h1>
      <div class="tabs"><button class="active">广场</button><button>关注</button><button>推荐</button></div>
      <button class="primary-button">+ 发帖</button>
    </header>
    <el-input class="community-search" placeholder="搜索你感兴趣的话题" />
    <div class="community-layout">
      <section class="post-list">
        <article v-for="post in posts" :key="post.id" class="card post-card">
          <div class="post-author"><span>{{ post.author.slice(0, 1) }}</span><strong>{{ post.author }} {{ post.grade }}</strong><small>{{ post.time }}</small></div>
          <p>{{ post.text }}</p>
          <img :src="post.image" :alt="post.text" />
          <div class="post-actions">
            <span><el-icon><Star /></el-icon>{{ post.likes }}</span>
            <span><el-icon><ChatDotRound /></el-icon>{{ post.comments }}</span>
            <span><el-icon><Share /></el-icon>{{ post.shares }}</span>
            <b>热评：好厉害！点赞！</b>
          </div>
        </article>
      </section>
      <aside class="card topic-panel">
        <h2 class="section-title">热门话题</h2>
        <div v-for="topic in topics" :key="topic.name">
          <strong>{{ topic.name }}</strong>
          <span>{{ topic.heat }}</span>
        </div>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.community-top {
  height: 52px;
  display: grid;
  grid-template-columns: 1fr auto 120px;
  align-items: center;
  gap: 20px;
}

.tabs {
  height: 38px;
  padding: 3px;
  display: flex;
  border-radius: 999px;
  background: #fff;
}

.tabs button {
  width: 64px;
  border: 0;
  border-radius: 999px;
  color: var(--muted);
  background: transparent;
}

.tabs .active {
  color: #fff;
  background: var(--primary);
}

.community-search {
  margin: 14px 0;
}

.community-layout {
  display: grid;
  grid-template-columns: 1fr 280px;
  gap: 16px;
}

.post-list {
  display: grid;
  gap: 14px;
}

.post-card {
  padding: 18px;
}

.post-author {
  display: flex;
  align-items: center;
  gap: 10px;
}

.post-author span {
  width: 38px;
  height: 38px;
  display: grid;
  place-items: center;
  border-radius: 50%;
  color: var(--primary);
  background: var(--primary-soft);
  font-weight: 900;
}

.post-author small {
  color: var(--muted);
}

.post-card img {
  width: 144px;
  height: 120px;
  object-fit: cover;
}

.post-actions {
  display: flex;
  align-items: center;
  gap: 22px;
  color: var(--primary);
}

.post-actions b {
  margin-left: auto;
  color: #f25c62;
}

.topic-panel {
  padding: 18px;
  align-self: start;
}

.topic-panel div {
  height: 42px;
  margin-bottom: 10px;
  padding: 0 14px;
  border-radius: 10px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: #f3f2f5;
}

.topic-panel div:first-of-type {
  color: var(--primary);
  background: var(--primary-soft);
}
</style>
