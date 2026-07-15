<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listCourses, listLessons } from '../../api/course'
import { ChatDotRound, Setting, FullScreen } from '@element-plus/icons-vue'

const route = useRoute()
const lessons = ref([])
const currentLesson = computed(() => lessons.value.find((item) => item.id === Number(route.params.lessonId)) || lessons.value[0] || {
  id: Number(route.params.lessonId), title: '课程加载中', duration: 0, status: '', glyph: '永', courseId: 1,
})

onMounted(async () => {
  try {
    const courses = await listCourses()
    const lessonGroups = await Promise.all(courses.map((course) => listLessons(course.id)))
    lessons.value = lessonGroups.flat()
  } catch (error) {
    ElMessage.error(error.message)
  }
})
</script>

<template>
  <div class="video-page">
    <section class="video-main">
      <div class="video-player">
        <router-link class="back-button" :to="`/courses/${currentLesson.courseId}`">‹</router-link>
        <div class="lesson-title">{{ currentLesson.title }}</div>
        <div class="video-actions">
          <el-icon><FullScreen /></el-icon>
          <el-icon><Setting /></el-icon>
        </div>
        <img
          src="https://images.unsplash.com/photo-1601987077677-5346c0c57d3f?auto=format&fit=crop&w=1200&q=80"
          alt="书法授课示例图"
        />
        <div class="play-controls">
          <button>‹</button>
          <button class="pause">Ⅱ</button>
          <button>›</button>
        </div>
        <div class="timeline">
          <span>04:32</span>
          <div><b></b></div>
          <span>15:00</span>
        </div>
      </div>
      <div class="notes">
        <div class="note-title">
          <h2>学习笔记</h2>
          <button class="ghost-button">+ 添加笔记</button>
        </div>
        <div class="note-card">12:30 横折钩的写法要点<br />注意起笔藏锋，折处要有力度，钩的出锋方向要自然</div>
        <div class="note-card blue">08:15 永字八法口诀<br />侧、勒、努、趯、策、掠、啄、磔，一人种基本笔法</div>
        <router-link class="primary-button practice-link" :to="`/practice/${currentLesson.id}`">进入临摹练习</router-link>
      </div>
    </section>

    <aside class="video-side">
      <h2>问答互动</h2>
      <span class="unread">12条未读</span>
      <div class="qa-card">
        <strong>user</strong>
        <p>text</p>
      </div>
      <div class="ask-box">
        <el-icon><ChatDotRound /></el-icon>
        <span>向老师提问...</span>
        <button>发送</button>
      </div>
      <h2>在线学员 (32人)</h2>
      <div class="lesson-list">
        <h3>课时列表</h3>
        <router-link v-for="(lesson, index) in lessons" :key="lesson.id" :to="`/video/${lesson.id}`" :class="{ active: lesson.id === currentLesson.id }">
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
.video-page {
  display: grid;
  grid-template-columns: minmax(760px, 1fr) 300px;
  gap: 16px;
}

.video-main,
.video-side {
  background: #fff;
}

.video-player {
  position: relative;
  height: 445px;
  overflow: hidden;
  background: #111;
}

.video-player img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  filter: grayscale(1) brightness(0.72);
}

.back-button,
.lesson-title,
.video-actions,
.play-controls,
.timeline {
  position: absolute;
  z-index: 1;
}

.back-button {
  top: 18px;
  left: 20px;
  width: 38px;
  height: 38px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: #fff;
  background: rgba(0, 0, 0, 0.36);
  font-size: 34px;
}

.lesson-title {
  top: 22px;
  left: 50%;
  transform: translateX(-50%);
  color: #fff;
  font-weight: 800;
}

.video-actions {
  top: 22px;
  right: 22px;
  display: flex;
  gap: 12px;
  color: #fff;
  font-size: 22px;
}

.play-controls {
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 38px;
}

.play-controls button {
  width: 38px;
  height: 38px;
  border: 0;
  border-radius: 50%;
  color: #fff;
  background: transparent;
  font-size: 38px;
}

.play-controls .pause {
  width: 66px;
  height: 66px;
  color: var(--primary);
  background: #fff;
  font-size: 26px;
}

.timeline {
  left: 28px;
  right: 28px;
  bottom: 18px;
  display: grid;
  grid-template-columns: 52px 1fr 52px;
  gap: 10px;
  align-items: center;
  color: #fff;
}

.timeline div {
  height: 4px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.45);
}

.timeline b {
  display: block;
  width: 38%;
  height: 100%;
  border-radius: inherit;
  background: var(--primary);
}

.notes {
  padding: 18px 8px 28px;
}

.note-title {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 18px;
  padding-right: 12px;
}

.note-title h2,
.video-side h2 {
  margin: 0 0 14px;
  font-size: 18px;
}

.note-card {
  margin-bottom: 10px;
  padding: 14px;
  border-radius: 12px;
  color: var(--primary);
  background: var(--primary-soft);
}

.note-card.blue {
  background: #e5f4ff;
}

.practice-link {
  display: inline-flex;
  margin-top: 8px;
}

.video-side {
  position: relative;
  padding: 16px;
}

.unread {
  position: absolute;
  top: 16px;
  right: 16px;
  padding: 5px 12px;
  border-radius: 999px;
  color: #f18bb5;
  background: #fff0f7;
  font-size: 12px;
}

.qa-card {
  margin-bottom: 14px;
}

.qa-card p {
  color: var(--muted);
}

.ask-box {
  height: 46px;
  margin-bottom: 24px;
  padding-left: 14px;
  display: grid;
  grid-template-columns: 24px 1fr 74px;
  align-items: center;
  border-radius: 999px;
  background: var(--primary-faint);
  color: var(--muted);
}

.ask-box button {
  height: 38px;
  border: 0;
  border-radius: 999px;
  color: #fff;
  background: var(--primary);
}

.lesson-list {
  margin-top: 54px;
  background: #fff;
  border: 1px solid var(--line);
}

.lesson-list h3 {
  margin: 0;
  padding: 18px;
  background: #f1eff5;
}

.lesson-list a {
  padding: 14px 18px;
  display: grid;
  grid-template-columns: 36px 1fr;
  gap: 12px;
  border-bottom: 1px solid var(--line);
}

.lesson-list a.active {
  color: var(--primary);
  background: var(--primary-soft);
}

.lesson-list span {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: #fff;
  background: #18bfa5;
}

.lesson-list p {
  margin: 4px 0 0;
  color: var(--muted);
  font-size: 13px;
}
</style>
