<script setup>
import { Bell, ChatDotRound, Star, User, Lightning, Reading } from '@element-plus/icons-vue'

const categories = [
  { label: '全部', count: 12, icon: Bell, active: true },
  { label: '点赞', count: 5, icon: Star },
  { label: '评论', count: 3, icon: ChatDotRound },
  { label: '关注', count: 4, icon: User },
  { label: '系统通知', count: '', icon: Lightning },
]

const messages = [
  { icon: '♡', title: '李晨 点赞了你的作品「永字八法」', time: '30分钟前', active: true },
  { icon: '💬', title: '王老师评论了你的作品：写得很棒，继续保持！', time: '1小时前' },
  { icon: '⚡', title: '恭喜你获得「书法达人」成就徽章！', time: '2小时前 · 系统' },
  { icon: '＋', title: '赵书画 关注了你', time: '3小时前' },
  { icon: '书', title: '你的课程「楷书基础班」新增了第8课内容', time: '昨天 · 课程更新' },
  { icon: '书', title: '你的课程「楷书基础班」新增了第8课内容', time: '昨天 · 课程更新' },
  { icon: '书', title: '你的课程「楷书基础班」新增了第8课内容', time: '昨天 · 课程更新' },
]
</script>

<template>
  <div class="messages-page plain-page">
    <header class="plain-header">
      <h1>消息通知</h1>
      <button>全部已读</button>
    </header>
    <div class="messages-layout">
      <aside class="message-cats">
        <h3>消息分类</h3>
        <button v-for="item in categories" :key="item.label" :class="{ active: item.active }">
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
          <b v-if="item.count">{{ item.count }}</b>
        </button>
        <em>18条未读</em>
      </aside>
      <main class="message-list">
        <article v-for="item in messages" :key="`${item.title}-${item.time}`" :class="{ active: item.active }">
          <div class="msg-icon">{{ item.icon }}</div>
          <div>
            <strong>{{ item.title }}</strong>
            <p>{{ item.time }}</p>
          </div>
          <i v-if="item.active"></i>
        </article>
      </main>
    </div>
  </div>
</template>

<style scoped>
.plain-page {
  margin: -24px -24px -40px;
  min-height: 100vh;
  background: #f2f2f4;
}

.plain-header {
  height: 64px;
  padding: 0 24px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-bottom: 1px solid #ddd;
  background: #fff;
}

.plain-header h1 {
  margin: 0;
  font-size: 24px;
}

.plain-header button {
  border: 0;
  border-radius: 999px;
  padding: 10px 18px;
  color: var(--muted);
  background: #f5f5f6;
}

.messages-layout {
  display: grid;
  grid-template-columns: 180px 620px 1fr;
  gap: 14px;
  padding: 16px 14px;
}

.message-cats {
  min-height: calc(100vh - 96px);
  padding: 14px 12px;
  border-radius: 14px;
  background: #fff;
}

.message-cats h3 {
  margin: 0 0 8px;
}

.message-cats button {
  width: 100%;
  height: 42px;
  border: 0;
  padding: 0 12px;
  border-radius: 12px;
  display: grid;
  grid-template-columns: 24px 1fr 28px;
  align-items: center;
  color: var(--muted);
  background: transparent;
  text-align: left;
}

.message-cats button.active {
  color: var(--primary);
  background: var(--primary-soft);
}

.message-cats b,
.message-cats em {
  border-radius: 999px;
  color: #fff;
  background: var(--primary);
  text-align: center;
  font-style: normal;
}

.message-cats em {
  display: inline-flex;
  margin-top: 12px;
  padding: 8px 12px;
  background: #ff9da7;
}

.message-list {
  display: grid;
  gap: 10px;
  align-content: start;
}

.message-list article {
  position: relative;
  min-height: 80px;
  padding: 18px;
  border-radius: 14px;
  display: grid;
  grid-template-columns: 52px 1fr 12px;
  align-items: center;
  background: #fff;
}

.message-list article.active {
  border: 2px solid var(--primary);
}

.msg-icon {
  width: 42px;
  height: 42px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: #ff5ea8;
  background: #ffeaf4;
}

.message-list article:nth-child(2) .msg-icon,
.message-list article:nth-child(4) .msg-icon {
  color: #12bfa5;
  background: #e6fff7;
}

.message-list article:nth-child(3) .msg-icon {
  color: #ffb800;
  background: #fff4dc;
}

.message-list article:nth-child(n+5) .msg-icon {
  color: var(--primary);
  background: var(--primary-soft);
}

.message-list p {
  margin: 4px 0 0;
  color: var(--muted);
  font-size: 13px;
}

.message-list i {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: var(--primary);
}
</style>
