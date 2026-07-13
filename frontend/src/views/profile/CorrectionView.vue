<template>
  <div class="correction-page">
    <section>
      <h1>作业批改详情</h1>
      <div class="my-work-card">
        <div class="work-head"><strong>我的作业</strong><span>小明同学 · 2025-06-12</span></div>
        <img src="https://images.unsplash.com/photo-1596495578065-6e0763fa1178?auto=format&fit=crop&w=900&q=80" alt="我的作业" />
        <div class="score-row">
          <strong>90分</strong>
          <span>dim</span>
          <div class="progress-line"><span style="width: 90%"></span></div>
        </div>
        <p>AI智能评分</p>
      </div>
    </section>
    <section class="correction-side">
      <div class="annotation-card">
        <h3>批改批注</h3>
        <div></div>
        <div></div>
        <div></div>
      </div>
      <div class="teacher-card">
        <h3>教师评语</h3>
        <article v-for="item in 3" :key="item">
          <img src="https://images.unsplash.com/photo-1494790108377-be9c29b29330?auto=format&fit=crop&w=100&q=80" alt="王芳老师" />
          <div>
            <strong>王芳老师</strong>
            <p>小明同学这次作业完成得非常棒！横画和竖画都有了明显进步，特别是横画的力度控制做得很好。竖画结尾的收笔动作需要再练习，可以参考我发送的视频里的示范。继续加油，下一步我们将进入偏旁部首的系统学习。</p>
          </div>
        </article>
      </div>
    </section>
  </div>
</template>

<style scoped>
.correction-page {
  display: grid;
  grid-template-columns: 460px 1fr;
  gap: 16px;
}

h1 {
  margin: 0 0 12px;
  font-size: 24px;
}

.my-work-card,
.annotation-card,
.teacher-card {
  border-radius: 18px;
  background: #fff;
  box-shadow: var(--shadow);
}

.my-work-card {
  padding: 16px;
}

.work-head {
  display: flex;
  justify-content: space-between;
  margin-bottom: 12px;
}

.work-head span {
  color: var(--muted);
  font-size: 13px;
}

.my-work-card img {
  width: 100%;
  height: 590px;
  border-radius: 14px;
  object-fit: cover;
}

.score-row {
  margin-top: 14px;
  display: grid;
  grid-template-columns: 92px 36px 1fr;
  align-items: center;
  gap: 8px;
}

.score-row strong {
  color: var(--primary);
  font-size: 36px;
}

.my-work-card p {
  color: var(--muted);
}

.correction-side {
  display: grid;
  gap: 16px;
}

.annotation-card {
  height: 236px;
  padding: 18px;
}

.annotation-card h3,
.teacher-card h3 {
  margin: 0 0 12px;
}

.annotation-card div {
  height: 38px;
  margin-bottom: 14px;
  border-radius: 10px;
  background: var(--primary-soft);
}

.teacher-card {
  padding: 18px;
}

.teacher-card article {
  min-height: 132px;
  margin-bottom: 12px;
  padding: 16px;
  border-radius: 14px;
  display: grid;
  grid-template-columns: 44px 1fr;
  gap: 12px;
  background: var(--primary-soft);
}

.teacher-card img {
  width: 44px;
  height: 44px;
  border-radius: 50%;
  object-fit: cover;
}

.teacher-card p {
  margin: 6px 0 0;
  color: var(--muted);
  line-height: 1.7;
}
</style>
