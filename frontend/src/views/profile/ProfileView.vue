<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { getMe } from '../../api/auth'
import { listCourses } from '../../api/course'
import { listWorks } from '../../api/work'
import { Bell, ChatDotRound, Document, Setting, Checked } from '@element-plus/icons-vue'

const currentUser = ref({
  avatarText: '书', name: '用户', level: 'Lv.1', grade: '', school: '', following: 0, followers: 0, works: 0,
})
const courses = ref([])
const works = ref([])

const shortcuts = [
  { label: '消息', path: '/messages', icon: Bell },
  { label: '聊天', path: '/chat', icon: ChatDotRound },
  { label: '作业', path: '/assignments', icon: Document },
  { label: '设置', path: '/settings', icon: Setting },
  { label: '批改', path: '/correction', icon: Checked },
]

onMounted(async () => {
  try {
    const [user, courseItems, workItems] = await Promise.all([getMe(), listCourses(), listWorks()])
    currentUser.value = user
    courses.value = courseItems
    works.value = workItems
  } catch (error) {
    ElMessage.error(error.message)
  }
})
</script>

<template>
  <div class="profile-page">
    <aside class="profile-side">
      <div class="card user-card">
        <div class="avatar-large">{{ currentUser.avatarText }}</div>
        <h2>{{ currentUser.name }}</h2>
        <span>{{ currentUser.level }}</span>
        <p>{{ currentUser.grade }} · 已学习92天 · {{ currentUser.school }}</p>
        <div class="user-stats">
          <strong>{{ currentUser.following }}<small>关注</small></strong>
          <strong>{{ currentUser.followers }}<small>粉丝</small></strong>
          <strong>{{ currentUser.works }}<small>作品</small></strong>
        </div>
      </div>
      <div class="schedule blue">楷书 第4课 · 横竖撇捺<br><span>今天16:00 · 王书洁老师</span></div>
      <div class="schedule cyan">行书 第8课 · 行笔节奏<br><span>明天10:30 · 林翰墨老师</span></div>
      <div class="checkin"><strong>28</strong><span>连续打卡天数</span><small>再坚持 2 天获得勋章</small></div>
      <div class="level-card">书法等级 · 3级 草书新秀 <span>780/1000 经验</span><div class="progress-line"><span style="width:78%"></span></div></div>
      <div class="advice"><strong>今日建议</strong><p>根据你的学习进度，建议今天完成楷书第4课，并练习横竖撇捺各20遍。</p></div>
    </aside>

    <section>
      <div class="card profile-section">
        <div class="section-row">
          <h2 class="section-title">我的课程</h2>
          <router-link to="/courses">查看全部</router-link>
        </div>
        <div class="mini-course-row">
          <router-link v-for="course in courses.slice(1, 4)" :key="course.id" :to="`/courses/${course.id}`">
            <div :class="course.color">{{ course.glyph }}</div>
            <strong>{{ course.title }}</strong>
            <p>第{{ course.learned }}课/{{ course.lessons }}课 · {{ Math.round((course.learned / course.lessons) * 100) }}%</p>
          </router-link>
        </div>
      </div>

      <div class="card profile-section">
        <div class="section-row">
          <h2 class="section-title">我的作品</h2>
          <router-link to="/works">查看全部</router-link>
        </div>
        <div class="work-strip">
          <img v-for="work in works.slice(0, 4)" :key="work.id" :src="work.image" :alt="work.title" />
        </div>
        <h2 class="section-title">学习数据概览</h2>
        <div class="data-grid">
          <div><strong>28</strong><span>连续打卡天数</span></div>
          <div><strong>386</strong><span>已学汉字数</span></div>
          <div><strong>48</strong><span>完成课时数</span></div>
          <div><strong>128</strong><span>获得点赞数</span></div>
        </div>
      </div>

      <div class="shortcut-row">
        <router-link v-for="item in shortcuts" :key="item.label" :to="item.path">
          <el-icon><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
        </router-link>
      </div>
    </section>
  </div>
</template>

<style scoped>
.profile-page {
  display: grid;
  grid-template-columns: 280px 1fr;
  gap: 18px;
}

.profile-side {
  display: grid;
  gap: 14px;
}

.user-card {
  padding: 24px;
  text-align: center;
}

.avatar-large {
  width: 92px;
  height: 92px;
  margin: 0 auto 12px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: #fff;
  background: var(--primary);
  font-size: 38px;
  font-weight: 900;
}

.user-card h2 {
  margin: 0 0 8px;
}

.user-card > span {
  display: inline-flex;
  padding: 6px 16px;
  border-radius: 999px;
  color: #fff;
  background: var(--primary);
  font-size: 13px;
}

.user-card p {
  color: var(--muted);
  font-size: 13px;
}

.user-stats {
  display: flex;
  justify-content: center;
  gap: 22px;
}

.user-stats small {
  display: block;
  color: var(--muted);
}

.schedule,
.checkin,
.level-card,
.advice {
  padding: 16px;
  border-radius: 14px;
  background: var(--primary-soft);
}

.schedule.cyan { background: #e4f8ff; }
.schedule span,
.checkin small,
.level-card span,
.advice p {
  color: var(--muted);
}

.checkin {
  color: #fff;
  background: linear-gradient(135deg, #775ce1, #a77af0);
}

.checkin strong {
  margin-right: 20px;
  font-size: 36px;
}

.profile-section {
  padding: 20px;
  margin-bottom: 16px;
}

.section-row {
  display: flex;
  justify-content: space-between;
}

.section-row a {
  color: var(--primary);
}

.mini-course-row {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 14px;
}

.mini-course-row a div {
  height: 110px;
  padding: 18px;
  font-size: 60px;
  font-weight: 900;
}

.mini-course-row .blue { color: #48c0da; background: #b9ecfa; }
.mini-course-row .pink { color: #f397b7; background: #ffd9dc; }
.mini-course-row .yellow { color: #f6d76a; background: #fff1b7; }

.mini-course-row strong,
.mini-course-row p {
  display: block;
  margin: 10px 0 0;
}

.mini-course-row p {
  color: var(--muted);
  font-size: 13px;
}

.work-strip {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
  margin-bottom: 24px;
}

.work-strip img {
  width: 100%;
  height: 190px;
  border-radius: 14px;
  object-fit: cover;
}

.data-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
}

.data-grid div {
  padding: 22px;
  border-radius: 14px;
  background: var(--primary-soft);
  text-align: center;
}

.data-grid div:nth-child(2) { background: #fff6e9; }
.data-grid div:nth-child(3) { background: #e9fbf2; }
.data-grid div:nth-child(4) { background: #fff0f8; }

.data-grid strong {
  display: block;
  color: var(--primary);
  font-size: 34px;
}

.data-grid span {
  color: var(--muted);
}

.shortcut-row {
  padding: 16px 120px;
  display: flex;
  justify-content: space-between;
  background: #fff;
}

.shortcut-row a {
  width: 74px;
  height: 74px;
  border-radius: 16px;
  display: grid;
  place-items: center;
  color: var(--primary);
  background: var(--primary-soft);
  font-weight: 700;
}
</style>
