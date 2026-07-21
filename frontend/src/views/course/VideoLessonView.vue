<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listCourses, listLessons } from '../../api/course'
import { ArrowLeft, ChatDotRound, Setting, FullScreen } from '@element-plus/icons-vue'

const route = useRoute()
const lessons = ref([])
const qaMessages = [
  { name: '林同学', text: '老师，横折钩转折处需要停顿吗？', role: 'student' },
  { name: '王老师', text: '需要稍作顿笔，再顺势向下行笔，转折会更有力量。', role: 'teacher' },
  { name: '陈同学', text: '收笔时笔锋应该朝哪个方向？', role: 'student' },
]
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
  <div class="video-lesson-page">
    <div class="page-toolbar">
      <router-link class="page-back" :to="`/courses/${currentLesson.courseId}`">
        <el-icon><ArrowLeft /></el-icon>
        <span>返回</span>
      </router-link>
    </div>

    <div class="video-page">
    <section class="video-main">
      <div class="video-player">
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
      <section class="side-section qa-section">
        <div class="side-section__header">
          <h2>问答互动</h2>
          <span class="unread">12条未读</span>
        </div>
        <div class="qa-messages">
          <div v-for="message in qaMessages" :key="`${message.name}-${message.text}`" class="qa-message" :class="message.role">
            <strong>{{ message.name }}</strong>
            <p>{{ message.text }}</p>
          </div>
        </div>
        <div class="ask-box">
          <el-icon><ChatDotRound /></el-icon>
          <span>向老师提问...</span>
          <button>发送</button>
        </div>
      </section>

      <section class="side-section students-section">
        <h2>在线学员 (32人)</h2>
      </section>

      <section class="side-section lessons-section">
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
      </section>
    </aside>
    </div>
  </div>
</template>

<style scoped>
.video-lesson-page {
  min-width: 0;
}

.page-toolbar {
  height: 42px;
  margin-bottom: 14px;
  display: flex;
  align-items: center;
}

.page-back {
  height: 38px;
  padding: 0 16px 0 12px;
  display: inline-flex;
  align-items: center;
  gap: 7px;
  border: 1px solid #ded5fa;
  border-radius: 12px;
  color: var(--primary);
  background: #fff;
  box-shadow: 0 6px 18px rgba(124, 92, 230, 0.1);
  font-size: 17px;
  font-weight: 700;
  transition: border-color 0.2s ease, background 0.2s ease, transform 0.2s ease;
}

.page-back:hover {
  border-color: var(--primary);
  background: var(--primary-faint);
  transform: translateX(-2px);
}

.page-back .el-icon {
  font-size: 18px;
}

.video-page {
  display: grid;
  grid-template-columns: minmax(680px, 1fr) minmax(360px, 24%);
  gap: 18px;
  align-items: stretch;
}

.video-main {
  display: flex;
  flex-direction: column;
  gap: 14px;
}

.video-player {
  position: relative;
  aspect-ratio: 2.68 / 1;
  min-height: 360px;
  max-height: 445px;
  overflow: hidden;
  background: #111;
  border: 1px solid var(--line);
  border-radius: 16px;
}

.video-player img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  filter: grayscale(1) brightness(0.72);
}

.lesson-title,
.video-actions,
.play-controls,
.timeline {
  position: absolute;
  z-index: 1;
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
  flex: 1;
  padding: 18px 16px 20px;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 16px;
}

.note-title {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 12px;
}

.note-title h2,
.side-section h2 {
  margin: 0;
  font-size: 18px;
  line-height: 1.45;
}

.note-card {
  margin-bottom: 8px;
  padding: 11px 14px;
  border-radius: 12px;
  color: var(--primary);
  background: var(--primary-soft);
  line-height: 1.55;
}

.note-card.blue {
  background: #e5f4ff;
}

.practice-link {
  display: inline-flex;
  margin-top: 6px;
}

.video-side {
  display: grid;
  grid-template-rows: auto auto minmax(0, 1fr);
  gap: 14px;
}

.side-section {
  padding: 18px;
  overflow: hidden;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 16px;
}

.side-section__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.unread {
  flex: 0 0 auto;
  padding: 5px 12px;
  border-radius: 999px;
  color: #f18bb5;
  background: #fff0f7;
  font-size: 12px;
}

.qa-messages {
  margin-top: 14px;
  display: grid;
  gap: 8px;
}

.qa-message {
  max-width: 92%;
  padding: 9px 11px;
  border-radius: 10px;
  background: #f6f3ff;
  line-height: 1.5;
}

.qa-message.teacher {
  margin-left: auto;
  color: #4f3ca6;
  background: var(--primary-soft);
}

.qa-message strong {
  font-size: 13px;
}

.qa-message p {
  margin: 3px 0 0;
  color: var(--muted);
  font-size: 13px;
}

.ask-box {
  height: 44px;
  margin-top: 12px;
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
  height: 100%;
  overflow: hidden;
  background: #fff;
  border: 1px solid var(--line);
  border-radius: 12px;
}

.lesson-list h3 {
  margin: 0;
  padding: 14px 16px;
  background: #f1eff5;
  font-size: 17px;
  line-height: 1.45;
}

.lesson-list a {
  padding: 12px 14px;
  display: grid;
  grid-template-columns: 36px 1fr;
  gap: 10px;
  align-items: center;
  border-bottom: 1px solid var(--line);
  line-height: 1.4;
}

.lesson-list a:last-child {
  border-bottom: 0;
}

.lesson-list strong {
  display: block;
  font-size: 14px;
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
  margin: 3px 0 0;
  color: var(--muted);
  font-size: 12px;
  line-height: 1.4;
}

.lessons-section {
  min-height: 0;
  padding: 0;
}

@media (max-width: 1180px) {
  .video-page {
    grid-template-columns: minmax(0, 1fr);
  }

  .video-side {
    display: grid;
    grid-template-columns: minmax(280px, 0.9fr) minmax(360px, 1.1fr);
    grid-template-rows: auto auto;
    align-items: start;
  }

  .students-section {
    grid-column: 1;
  }

  .lessons-section {
    grid-column: 2;
    grid-row: 1 / span 2;
  }
}

@media (max-width: 760px) {
  .video-page {
    gap: 12px;
  }

  .video-player {
    min-height: 260px;
  }

  .video-side {
    display: block;
  }

  .side-section + .side-section {
    margin-top: 12px;
  }
}
</style>
