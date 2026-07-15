<script setup>
import { onMounted, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { listCourses } from '../api/course'
import { getOverview } from '../api/statistics'
import CourseCard from '../components/CourseCard.vue'

const homeData = reactive({
  greeting: '早上好，欢迎回来！',
  subtitle: '今天也要努力练字哦～',
  recommend: { title: '永字八法入门精讲', meta: '从基础笔画开始系统学习' },
  tasks: ['完成楷书练习 20 分钟', '观看一节视频课'],
  weeklyPercent: 78,
  courses: [],
  activities: ['春节写福字', '书法大赛报名', '打卡21天挑战', '暑期集训营'],
  friends: [
    { name: '书法小达人', action: '刚刚完成了行书练习', badge: '天下第一行书' },
    { name: '墨香少年', action: '获得了楷书进阶勋章', badge: '结构均衡' },
    { name: '小书仙', action: '发布了作品《春》', badge: '新作品' },
  ],
  overview: { checkinDays: 0, studyHours: 0, level: 0, finished: 0, exp: 0, nextExp: 1000 },
})

onMounted(async () => {
  try {
    const [overview, courses] = await Promise.all([getOverview(), listCourses()])
    homeData.overview = overview
    homeData.courses = courses.slice(0, 2)
    homeData.subtitle = `今天也要努力练字哦～ 已连续打卡 ${overview.checkinDays} 天`
  } catch (error) {
    ElMessage.error(error.message)
  }
})
</script>

<template>
  <div class="home-page split">
    <section class="home-main">
      <div class="home-hero">
        <h1 class="page-title">{{ homeData.greeting }}</h1>
        <p class="muted">{{ homeData.subtitle }}</p>
      </div>

      <div class="hero-grid">
        <div class="recommend-card">
          <p>今日推荐 · 楷书基础</p>
          <h2>{{ homeData.recommend.title }}</h2>
          <div class="recommend-meta">
            <span>{{ homeData.recommend.meta }}</span>
            <router-link class="learn-button" to="/courses/1">继续学习</router-link>
          </div>
        </div>
        <div class="card task-card">
          <h3>今日任务</h3>
          <div v-for="task in homeData.tasks" :key="task" class="task-item">{{ task }}</div>
        </div>
        <div class="card percent-card">
          <div class="circle">{{ homeData.weeklyPercent }}%</div>
          <strong>本周完成度</strong>
        </div>
      </div>

      <div class="section-row">
        <h2 class="section-title">为你推荐的课程</h2>
        <router-link to="/courses">查看全部 ></router-link>
      </div>
      <div class="course-row">
        <CourseCard v-for="course in homeData.courses" :key="course.id" :course="course" />
      </div>

      <div class="section-row compact">
        <h2 class="section-title">活动专区</h2>
        <a>查看全部 ></a>
      </div>
      <div class="activity-row">
        <div v-for="activity in homeData.activities" :key="activity">{{ activity }}</div>
      </div>

      <div class="section-row compact">
        <h2 class="section-title">好友动态</h2>
        <a>查看更多 ></a>
      </div>
      <div class="friend-row">
        <div v-for="friend in homeData.friends" :key="friend.name" class="card friend-card">
          <div class="friend-head">
            <span></span>
            <strong>{{ friend.name }}</strong>
          </div>
          <p>{{ friend.action }}</p>
          <div class="friend-badge">{{ friend.badge }}</div>
        </div>
      </div>
    </section>

    <aside class="right-panel">
      <h2 class="section-title">学习概览</h2>
      <div class="overview-main">
        <strong>{{ homeData.overview.checkinDays }}</strong>
        <span>连续打卡天数</span>
        <small>再坚持 2 天获得勋章</small>
      </div>
      <div class="stat-grid">
        <div><strong>{{ homeData.overview.studyHours }}h</strong><span>总学习</span></div>
        <div><strong>{{ homeData.overview.level }}级</strong><span>书法等级</span></div>
        <div><strong>{{ homeData.overview.finished }}</strong><span>完成字帖</span></div>
      </div>
      <h2 class="section-title">最新成就</h2>
      <div class="card side-card">
        <span class="badge-dot"></span>
        <strong>书法等级 · 3级 草书新秀</strong>
        <p>{{ homeData.overview.exp }}/{{ homeData.overview.nextExp }} 经验</p>
        <div class="progress-line"><span style="width: 78%"></span></div>
      </div>
      <div class="card side-card">
        <h3>老师留言</h3>
        <p><strong>王老师</strong> 今天的永字练习很好！撇捺有进步了。</p>
      </div>
      <div class="card side-card">
        <h3>今日课程安排</h3>
        <p><strong>楷书第4课</strong></p>
        <p class="muted">teacher · 16:00</p>
      </div>
      <div class="card side-card">
        <h3>学习路径</h3>
        <p>学习进度 38%，下一阶段还需完成2课</p>
        <div class="progress-line"><span style="width: 38%"></span></div>
      </div>
    </aside>
  </div>
</template>

<style scoped>
.home-page {
  height: calc(100vh - 64px);
  overflow: visible;
}

.home-main {
  min-height: 0;
}

.home-hero {
  margin-bottom: 12px;
}

.home-hero h1 {
  font-size: 26px;
}

.home-hero p {
  font-size: 14px;
}

.hero-grid {
  display: grid;
  grid-template-columns: 1.15fr 1fr 0.9fr;
  gap: 14px;
}

.recommend-card {
  min-height: 136px;
  padding: 18px 22px;
  border-radius: 20px;
  color: #fff;
  background: linear-gradient(135deg, #9b78f3, #7560de);
}

.recommend-card p,
.recommend-card span {
  color: rgba(255, 255, 255, 0.78);
}

.recommend-card h2 {
  margin: 12px 0 0;
  font-size: 23px;
}

.recommend-meta {
  margin-top: 18px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 28px;
}

.learn-button {
  flex: 0 0 auto;
  display: inline-flex;
  padding: 8px 24px;
  border-radius: 999px;
  color: #fff;
  background: rgba(255, 255, 255, 0.22);
}

.task-card,
.percent-card {
  padding: 18px;
}

.task-card h3 {
  margin: 0 0 12px;
}

.task-item {
  padding: 10px 14px;
  margin-bottom: 8px;
  border-radius: 12px;
  background: #eefaf2;
}

.task-item + .task-item {
  background: #fff4df;
}

.percent-card {
  display: grid;
  place-items: center;
}

.circle {
  width: 74px;
  height: 74px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: var(--primary);
  font-weight: 900;
  background: #d9cdfb;
}

.section-row {
  margin-top: 12px;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.section-row.compact {
  margin-top: 12px;
}

.section-title {
  margin-bottom: 10px;
  font-size: 18px;
}

.section-row a {
  color: var(--primary);
  font-size: 14px;
}

.course-row {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 14px;
}

.home-page :deep(.glyph-card__top) {
  height: 92px;
  padding: 14px;
  font-size: 54px;
}

.home-page :deep(.glyph-card__body) {
  padding: 10px 14px;
}

.home-page :deep(.glyph-card__title) {
  margin-bottom: 4px;
}

.home-page :deep(.glyph-card__meta) {
  margin-bottom: 8px;
  font-size: 12px;
}

.activity-row {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 14px;
}

.activity-row div {
  min-height: 42px;
  padding: 10px 16px;
  border-radius: 16px;
  font-weight: 800;
  background: #fff1bd;
}

.activity-row div:nth-child(2) { background: #e1d5ff; }
.activity-row div:nth-child(3) { background: #b9ecfa; }
.activity-row div:nth-child(4) { background: #ffd9dc; }

.friend-row {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 14px;
}

.friend-card {
  padding: 12px;
}

.friend-head {
  display: flex;
  align-items: center;
  gap: 10px;
}

.friend-head span {
  flex: 0 0 auto;
  width: 30px;
  height: 30px;
  border-radius: 50%;
  background: #d9c8ff;
}

.friend-head strong {
  line-height: 30px;
}

.friend-card p {
  margin: 4px 0 8px;
  color: var(--muted);
  font-size: 12px;
}

.friend-badge {
  padding: 8px;
  border-radius: 12px;
  color: var(--primary);
  background: var(--primary-soft);
  text-align: center;
  font-weight: 800;
}

.right-panel {
  margin: -24px -24px 0 0;
  padding: 24px 14px;
  background: #fff;
  min-height: 0;
}

.overview-main {
  min-height: 82px;
  padding: 16px;
  border-radius: 16px;
  color: #fff;
  background: linear-gradient(135deg, #755be1, #a77af0);
}

.overview-main strong {
  margin-right: 18px;
  font-size: 36px;
}

.overview-main small {
  display: block;
  margin-left: 62px;
  color: rgba(255, 255, 255, 0.78);
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 10px;
  margin: 14px 0 18px;
}

.stat-grid div {
  padding: 18px 8px;
  border-radius: 14px;
  background: #e9f8ef;
  text-align: center;
}

.stat-grid div:nth-child(2) { background: #eef2ff; }
.stat-grid div:nth-child(3) { background: #fff7db; }

.stat-grid strong,
.stat-grid span {
  display: block;
}

.stat-grid strong {
  color: var(--primary);
}

.stat-grid span {
  color: var(--muted);
  font-size: 12px;
}

.side-card {
  padding: 18px;
  margin-bottom: 14px;
}

.side-card h3 {
  margin: 0 0 10px;
}

.badge-dot {
  width: 24px;
  height: 24px;
  display: inline-block;
  margin-right: 10px;
  border-radius: 50%;
  background: var(--primary);
}
</style>
