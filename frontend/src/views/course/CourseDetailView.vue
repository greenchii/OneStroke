<script setup>
import { computed, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getCourseDetail } from '../../api/course'
import { Medal, VideoCamera, ChatRound } from '@element-plus/icons-vue'

const route = useRoute()
const course = ref({
  id: Number(route.params.id), title: '', teacher: '', lessons: [], benefits: [], reviews: [],
  students: 0, rating: 0, learned: 0, glyph: '', style: '', level: '', age: '', desc: '',
})
const courseLessons = computed(() => course.value.lessons || [])
const reviews = computed(() => course.value.reviews || [])
const startLessonId = computed(() => courseLessons.value[2]?.id || courseLessons.value[0]?.id || 0)

async function loadCourse(id) {
  try {
    course.value = await getCourseDetail(id)
  } catch (error) {
    ElMessage.error(error.message)
  }
}

watch(() => route.params.id, loadCourse, { immediate: true })
</script>

<template>
  <div class="detail-page split">
    <section>
      <div class="detail-heading">
        <router-link class="back" to="/courses">‹</router-link>
        <h1 class="page-title">课程详情</h1>
      </div>
      <div class="detail-hero">
        <div>
          <h2>{{ course.title }}完整课程</h2>
          <p>由{{ course.teacher }}主讲 · 共{{ courseLessons.length }}课 · 累计学员 {{ course.students }}名</p>
          <span class="tag">{{ course.style }}</span>
          <router-link class="start-button" :to="`/video/${startLessonId}`">立即学习</router-link>
        </div>
        <div class="hero-glyph">{{ course.glyph }}</div>
      </div>

      <h2 class="section-title">课程亮点</h2>
      <div class="feature-row">
        <div class="card feature"><el-icon><Medal /></el-icon><strong>{{ course.level }}</strong><span>系统训练</span></div>
        <div class="card feature"><el-icon><VideoCamera /></el-icon><strong>视频讲解</strong><span>专业示范演示</span></div>
        <div class="card feature"><el-icon><ChatRound /></el-icon><strong>互动答疑</strong><span>老师实时解答</span></div>
      </div>

      <h2 class="section-title">课程大纲</h2>
      <div class="outline-list">
        <router-link v-for="lesson in courseLessons" :key="lesson.id" :to="`/video/${lesson.id}`" class="card outline-item">
          <span>{{ lesson.glyph }}</span>
          <div>
            <strong>{{ lesson.title }}</strong>
            <p>{{ lesson.duration }}分钟 · 视频课</p>
          </div>
          <b>▷</b>
        </router-link>
      </div>

      <div class="card course-desc">
        <h3>{{ course.title }} 系统学习从零开始</h3>
        <div class="desc-tags">
          <span>{{ course.style }}</span>
          <span>{{ course.level }}</span>
          <span>{{ course.age }}</span>
        </div>
        <div class="desc-stats">
          <strong>{{ courseLessons.length }}课时</strong>
          <strong>{{ course.students }}人在学</strong>
          <strong>{{ course.rating }}星</strong>
          <strong>{{ courseLessons.length ? Math.round((course.learned / courseLessons.length) * 100) : 0 }}%进度</strong>
        </div>
        <p>{{ course.desc }}</p>
      </div>
    </section>

    <aside>
      <h2 class="section-title">学员评价</h2>
      <router-link class="rating-card" :to="`/courses/${course.id}/reviews`">
        <strong>{{ course.rating }}</strong>
        <span>☆</span>
        <p>{{ course.students }}名学员评分</p>
      </router-link>
      <div v-for="review in reviews" :key="review.name" class="card review-card">
        <strong>{{ review.name }}</strong>
        <span>{{ review.star }}星</span>
        <p>{{ review.content }}</p>
      </div>
      <div class="card benefit-card">
        <h3>开课权益</h3>
        <p>✓ 专业示范讲解</p>
        <p>✓ 互动答疑</p>
        <p>✓ 课后练习建议</p>
      </div>
      <div class="lesson-panel">
        <h3>课时列表</h3>
        <router-link v-for="(lesson, index) in courseLessons" :key="lesson.id" :to="`/video/${lesson.id}`" :class="{ active: index === 2 }">
          <span>{{ index + 1 }}</span>
          <div>
            <strong>{{ lesson.title }}</strong>
            <p>时长 {{ lesson.duration }}分钟 · {{ lesson.status }}</p>
          </div>
        </router-link>
      </div>
    </aside>
  </div>
</template>

<style scoped>
.detail-heading {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 18px;
}

.back {
  width: 38px;
  height: 38px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: var(--primary);
  background: #fff;
  font-size: 34px;
}

.detail-hero {
  min-height: 200px;
  padding: 26px;
  margin-bottom: 22px;
  display: flex;
  justify-content: space-between;
  border-radius: 20px;
  color: #fff;
  background: linear-gradient(135deg, #7560ef, #a77af0);
}

.detail-hero h2 {
  margin: 0 0 12px;
  font-size: 30px;
}

.tag {
  display: inline-flex;
  margin: 14px 0 24px;
  padding: 6px 14px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.22);
}

.start-button {
  display: block;
  width: 180px;
  padding: 12px 0;
  border-radius: 999px;
  color: var(--primary);
  background: #fff;
  text-align: center;
  font-weight: 800;
}

.hero-glyph {
  width: 160px;
  height: 140px;
  border-radius: 18px;
  display: grid;
  place-items: center;
  color: rgba(255, 255, 255, 0.32);
  background: rgba(255, 255, 255, 0.22);
  font-size: 82px;
  font-weight: 900;
}

.feature-row {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 14px;
  margin-bottom: 20px;
}

.feature {
  min-height: 80px;
  padding: 18px;
  display: grid;
  grid-template-columns: 46px 1fr;
  column-gap: 12px;
  align-items: center;
}

.feature .el-icon {
  grid-row: span 2;
  width: 46px;
  height: 46px;
  border-radius: 12px;
  display: grid;
  place-items: center;
  color: var(--primary);
  background: var(--primary-soft);
}

.feature span {
  color: var(--muted);
  font-size: 13px;
}

.outline-list {
  display: grid;
  gap: 10px;
}

.outline-item {
  min-height: 58px;
  padding: 14px 18px;
  display: grid;
  grid-template-columns: 38px 1fr 20px;
  align-items: center;
  gap: 14px;
}

.outline-item span {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: var(--primary);
  background: #d9c8ff;
  font-weight: 900;
}

.outline-item p {
  margin: 3px 0 0;
  color: var(--muted);
  font-size: 13px;
}

.course-desc {
  margin-top: 10px;
  padding: 22px;
}

.desc-tags,
.desc-stats {
  display: flex;
  gap: 12px;
  margin: 14px 0;
}

.desc-tags span {
  padding: 7px 12px;
  border-radius: 999px;
  color: var(--primary);
  background: var(--primary-soft);
}

.desc-stats {
  justify-content: space-between;
  padding: 18px;
  border-radius: 12px;
  background: #f5f2fb;
}

.rating-card {
  display: block;
  padding: 20px;
  margin-bottom: 14px;
  border-radius: 16px;
  background: #fff;
  cursor: pointer;
  transition: transform 0.2s ease;
}

.rating-card:hover {
  transform: translateY(-2px);
}

.rating-card strong {
  color: var(--primary);
  font-size: 42px;
}

.rating-card span {
  color: #ffb800;
  font-size: 24px;
}

.rating-card p,
.review-card p {
  color: var(--muted);
}

.review-card,
.benefit-card {
  padding: 18px;
  margin-bottom: 14px;
}

.review-card span {
  float: right;
  color: #ffb800;
}

.lesson-panel {
  overflow: hidden;
  border-radius: 16px;
  background: #fff;
}

.lesson-panel h3 {
  margin: 0;
  padding: 18px;
  background: #f1eff5;
}

.lesson-panel a {
  padding: 14px 18px;
  display: grid;
  grid-template-columns: 36px 1fr;
  gap: 12px;
  border-bottom: 1px solid var(--line);
}

.lesson-panel a.active {
  color: var(--primary);
  background: var(--primary-soft);
}

.lesson-panel span {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: #fff;
  background: #18bfa5;
}

.lesson-panel p {
  margin: 4px 0 0;
  color: var(--muted);
  font-size: 13px;
}
</style>
