<template>
  <div class="assignment-page two-column-page">
    <main>
      <header class="page-head">
        <h1>作业布置与提交</h1>
        <span>⏰ 截止时间: 明日20:00</span>
      </header>
      <section class="require-card">
        <h3>本次作业要求</h3>
        <div>☑ 临摹颜真卿《多宝塔碑》中的5个字帖，要求笔法规范，结构匀称</div>
        <div>☑ 使用毛笔书写，选用宣纸或练习纸均可，每字大小约5cm×5cm</div>
        <div>☑ 拍照上传，保证光线充足，图片清晰，背景简洁</div>
        <div>☑</div>
      </section>
      <section class="upload-card" v-for="item in 2" :key="item">
        <span></span>
        <strong>点击或拖拽上传作品照片</strong>
        <p>支持 JPG、PNG 格式，单张最大 10MB</p>
        <button>选择文件上传</button>
      </section>
    </main>
    <aside>
      <h2>历史作业</h2>
      <h3>范文参考</h3>
      <div class="sample-card">
        <img src="https://images.unsplash.com/photo-1616593969747-4797dc75033e?auto=format&fit=crop&w=700&q=80" alt="范文参考" />
        <strong>王老师示范作品</strong>
        <p>注意起笔藏锋、行笔中锋、收笔回锋，保持气韵贯通</p>
      </div>
    </aside>
  </div>
</template>

<style scoped>
.two-column-page {
  display: grid;
  grid-template-columns: minmax(680px, 1fr) 320px;
  gap: 16px;
}

.page-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 14px;
}

.page-head h1 {
  margin: 0;
  font-size: 24px;
}

.page-head span {
  padding: 9px 18px;
  border-radius: 999px;
  color: #ff7676;
  background: #fff1e9;
}

.require-card,
.upload-card,
.sample-card {
  border-radius: 18px;
  background: #fff;
  box-shadow: var(--shadow);
}

.require-card {
  padding: 18px 20px 24px;
}

.require-card h3 {
  margin: 0 0 14px;
}

.require-card div {
  min-height: 40px;
  margin-bottom: 12px;
  padding: 12px 16px;
  border-radius: 10px;
  background: var(--primary-soft);
}

.require-card div:nth-child(3) { background: #e7f4ff; }
.require-card div:nth-child(4) { background: #e2faef; }
.require-card div:nth-child(5) { background: #fff2e5; }

.upload-card {
  height: 176px;
  margin-top: 16px;
  display: grid;
  place-items: center;
  align-content: center;
}

.upload-card span {
  width: 58px;
  height: 58px;
  border-radius: 50%;
  background: var(--primary-soft);
}

.upload-card p {
  margin: 8px 0 12px;
  color: var(--muted);
  font-size: 13px;
}

.upload-card button {
  border: 0;
  border-radius: 999px;
  padding: 10px 20px;
  color: #fff;
  background: var(--primary);
}

aside {
  padding-top: 4px;
}

aside h2,
aside h3 {
  margin: 0 0 12px;
}

.sample-card {
  min-height: 700px;
  padding: 14px;
}

.sample-card img {
  width: 100%;
  height: 160px;
  border-radius: 14px;
  object-fit: cover;
}

.sample-card strong {
  display: block;
  margin: 14px 0 8px;
}

.sample-card p {
  color: var(--muted);
  font-size: 13px;
}
</style>
