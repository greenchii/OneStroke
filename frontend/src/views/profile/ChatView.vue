<template>
  <div class="chat-page">
    <aside class="chat-list">
      <h3>消息列表</h3>
      <div class="chat-contact active">
        <span>晨</span>
        <div><strong>李晨</strong><p>你：好的！明天见</p></div>
        <em>刚刚</em>
      </div>
      <div v-for="(item, index) in ['王小明', '李小雯', '李小雯', '李小雯', '李小雯', '李小雯', '李小雯', '李小雯']" :key="`${item}-${index}`" class="chat-contact">
        <span>{{ item.slice(0, 1) }}</span>
        <div><strong>{{ item }}</strong><p>你的字写得真好看！</p></div>
        <em>昨天</em>
      </div>
    </aside>
    <section class="chat-main">
      <header class="chat-header">
        <router-link to="/profile">‹</router-link>
        <span>晨</span>
        <div><strong>李晨</strong><p>在线 · 六年级书法爱好者</p></div>
        <b>▧ ···</b>
      </header>
      <main class="chat-body">
        <div class="bubble-row left"><span>晨</span><p>你最近练的永字八法写得好棒！</p></div>
        <div class="bubble-row right"><p>谢谢！我练了好久呢，你的隶书也超棒！</p></div>
        <div class="bubble-row left image"><span>晨</span><img src="https://images.unsplash.com/photo-1604537529428-15bcbeecfe4d?auto=format&fit=crop&w=500&q=80" alt="聊天图片" /></div>
        <div class="bubble-row right"><p>好的！明天一起去社区分享吧！</p></div>
      </main>
      <footer class="chat-input">
        <button>▧</button>
        <input placeholder="发消息..." />
        <button class="send">➤</button>
      </footer>
    </section>
  </div>
</template>

<style scoped>
.chat-page {
  margin: -24px -24px -40px;
  height: 100vh;
  display: grid;
  grid-template-columns: 285px 1fr;
  background: #f2f2f4;
}

.chat-list {
  border-right: 1px solid #ddd;
  background: #fff;
}

.chat-list h3 {
  height: 30px;
  margin: 0;
  padding-left: 0;
  line-height: 30px;
}

.chat-contact {
  height: 64px;
  padding: 0 14px;
  display: grid;
  grid-template-columns: 44px 1fr 42px;
  gap: 10px;
  align-items: center;
}

.chat-contact.active {
  background: var(--primary-soft);
}

.chat-contact span,
.chat-header span,
.bubble-row span {
  width: 40px;
  height: 40px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: #16b887;
  background: #def8ed;
  font-weight: 900;
}

.chat-contact p,
.chat-contact em,
.chat-header p {
  margin: 2px 0 0;
  color: var(--muted);
  font-size: 12px;
  font-style: normal;
}

.chat-main {
  display: grid;
  grid-template-rows: 64px 1fr 64px;
}

.chat-header {
  padding: 0 24px;
  display: grid;
  grid-template-columns: 24px 42px 1fr 80px;
  align-items: center;
  gap: 12px;
  border-bottom: 1px solid #ddd;
  background: #fff;
}

.chat-header a {
  font-size: 30px;
}

.chat-header b {
  text-align: right;
}

.chat-body {
  position: relative;
  padding: 16px 20px;
}

.bubble-row {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 40px;
}

.bubble-row p {
  max-width: 420px;
  margin: 0;
  padding: 16px;
  border-radius: 14px;
  background: #fff;
}

.bubble-row.right {
  justify-content: flex-end;
}

.bubble-row.right p {
  color: #fff;
  background: var(--primary);
}

.bubble-row.image img {
  width: 225px;
  height: 145px;
  border-radius: 12px;
  object-fit: cover;
}

.chat-input {
  padding: 12px 16px;
  display: grid;
  grid-template-columns: 32px 1fr 44px;
  gap: 12px;
  border-top: 1px solid #ddd;
  background: #fff;
}

.chat-input input {
  border: 0;
  border-radius: 999px;
  padding: 0 18px;
  background: #f2f2f4;
  outline: 0;
}

.chat-input button {
  border: 0;
  border-radius: 50%;
  color: var(--muted);
  background: transparent;
}

.chat-input .send {
  color: #fff;
  background: var(--primary);
}
</style>
