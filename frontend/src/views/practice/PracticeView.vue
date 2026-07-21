<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft, Check, EditPen, Delete, RefreshLeft, Grid, View } from '@element-plus/icons-vue'
import { listCourses, listLessons } from '../../api/course'
import {
  createPracticeRecord,
  getPracticeTips,
  updatePracticeRecord,
  uploadPracticeImage,
} from '../../api/practice'
import { savePracticeSession } from './practiceSave'

const route = useRoute()
const lessons = ref([])
const practiceTips = ref([])
const colors = ['#241f36', '#ee3f4d', '#18bfa5', '#8f63f4']
const lesson = computed(() => lessons.value.find((item) => item.id === Number(route.params.lessonId)) || lessons.value[0] || {
  id: Number(route.params.lessonId), title: '练习加载中', glyph: '永', courseId: 1,
})
const canvasRef = ref(null)
const ctx = ref(null)
const drawing = ref(false)
const penSize = ref(4)
const color = ref('#241f36')
const showGrid = ref(true)
const showReference = ref(false)
const referenceOpacity = ref(30)
const saving = ref(false)
const savedRecordId = ref(null)

function getPoint(event) {
  const rect = canvasRef.value.getBoundingClientRect()
  return { x: event.clientX - rect.left, y: event.clientY - rect.top }
}

function startDraw(event) {
  drawing.value = true
  const point = getPoint(event)
  ctx.value.beginPath()
  ctx.value.moveTo(point.x, point.y)
}

function draw(event) {
  if (!drawing.value) return
  const point = getPoint(event)
  ctx.value.lineWidth = penSize.value
  ctx.value.lineCap = 'round'
  ctx.value.lineJoin = 'round'
  ctx.value.strokeStyle = color.value
  ctx.value.lineTo(point.x, point.y)
  ctx.value.stroke()
}

function stopDraw() {
  drawing.value = false
}

function clearCanvas() {
  ctx.value.clearRect(0, 0, canvasRef.value.width, canvasRef.value.height)
}

function canvasToPngFile() {
  return new Promise((resolve, reject) => {
    canvasRef.value.toBlob((blob) => {
      if (!blob) {
        reject(new Error('练字图片生成失败'))
        return
      }
      resolve(new File([blob], `practice-${lesson.value.id}.png`, { type: 'image/png' }))
    }, 'image/png')
  })
}

async function savePractice() {
  if (saving.value) return
  saving.value = true
  try {
    const imageFile = await canvasToPngFile()
    const uploaded = await uploadPracticeImage(imageFile)
    const feedback = `“${lesson.value.glyph}”字整体结构较稳，建议横画保持平稳，竖钩收笔更果断。`
    const payload = {
      title: `${lesson.value.glyph}字练习`,
      date: new Date().toLocaleDateString('zh-CN'),
      course: lesson.value.title,
      image: uploaded.url,
      summary: `完成“${lesson.value.glyph}”字临摹练习。`,
      teacherComment: feedback,
    }
    const record = await savePracticeSession({
      recordId: savedRecordId.value,
      payload,
      create: createPracticeRecord,
      update: updatePracticeRecord,
    })
    savedRecordId.value = record.id
    ElMessage.success('保存成功')
  } catch (error) {
    ElMessage.error(error.message)
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  const canvas = canvasRef.value
  const rect = canvas.getBoundingClientRect()
  canvas.width = rect.width * window.devicePixelRatio
  canvas.height = rect.height * window.devicePixelRatio
  ctx.value = canvas.getContext('2d')
  ctx.value.scale(window.devicePixelRatio, window.devicePixelRatio)

  try {
    const [courses, tips] = await Promise.all([listCourses(), getPracticeTips()])
    const lessonGroups = await Promise.all(courses.map((course) => listLessons(course.id)))
    lessons.value = lessonGroups.flat()
    practiceTips.value = tips
  } catch (error) {
    ElMessage.error(error.message)
  }
})
</script>

<template>
  <div class="practice-screen">
    <div class="page-toolbar">
      <router-link class="page-back" to="/notebook">
        <el-icon><ArrowLeft /></el-icon>
        <span>返回</span>
      </router-link>
    </div>

    <div class="practice-page">
    <aside class="reference-panel">
      <h2>字帖参考</h2>
      <p class="muted">颜真卿楷书 · 第5课</p>
      <div class="divider"></div>
      <strong>当前练习字: {{ lesson.glyph }}</strong>
      <div class="reference-glyph">{{ lesson.glyph }}</div>
      <strong>笔法要点</strong>
      <div class="tip-list">
        <div v-for="(tip, index) in practiceTips" :key="tip"><span>tp</span>{{ index + 1 }} {{ tip }}</div>
      </div>
    </aside>

    <section class="writing-panel">
      <header class="practice-header">
        <h1>书写区域</h1>
        <div class="header-actions">
          <button class="save-button" :disabled="saving" @click="savePractice">
            <el-icon><Check /></el-icon>{{ saving ? '保存中...' : '保存练字' }}
          </button>
          <button class="ghost-button" @click="showGrid = !showGrid"><el-icon><Grid /></el-icon>显示格线</button>
          <button class="ghost-button" @click="showReference = !showReference"><el-icon><View /></el-icon>叠加参考</button>
          <button class="ghost-button green" @click="clearCanvas"><el-icon><RefreshLeft /></el-icon>清除重写</button>
        </div>
      </header>
      <div class="toolbar">
        <span>工具</span>
        <button class="tool active"><el-icon><EditPen /></el-icon></button>
        <button class="tool"><el-icon><Delete /></el-icon></button>
        <button class="tool"><el-icon><RefreshLeft /></el-icon></button>
        <span>粗细</span>
        <el-slider v-model="penSize" :min="2" :max="12" style="width: 160px" />
        <span>颜色</span>
        <button
          v-for="item in colors"
          :key="item"
          class="color-dot"
          :class="{ selected: color === item }"
          :style="{ background: item }"
          :aria-label="`选择颜色 ${item}`"
          :aria-pressed="color === item"
          @click="color = item"
        ></button>
        <span>参考透明度</span>
        <el-slider v-model="referenceOpacity" :min="10" :max="80" style="width: 120px" />
      </div>
      <div class="canvas-wrap" :class="{ grid: showGrid }">
        <div v-if="showReference" class="reference-overlay" :style="{ opacity: referenceOpacity / 100 }">{{ lesson.glyph }}</div>
        <canvas
          ref="canvasRef"
          @pointerdown="startDraw"
          @pointermove="draw"
          @pointerup="stopDraw"
          @pointerleave="stopDraw"
        ></canvas>
      </div>
      <div class="ai-panel">
        <h3>AI实时批改</h3>
        <p>您的“{{ lesson.glyph }}”字写得不错！建议注意：横画保持平稳，竖钩收笔更果断。</p>
      </div>
    </section>
    </div>
  </div>
</template>

<style scoped>
.practice-screen {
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

.practice-page {
  display: grid;
  grid-template-columns: 280px 1fr;
  gap: 24px;
}

.reference-panel {
  padding: 4px 6px;
}

.reference-panel h2,
.practice-header h1 {
  margin: 0 0 10px;
  font-size: 20px;
}

.divider {
  height: 1px;
  margin: 70px 0 18px;
  background: var(--line);
}

.reference-glyph {
  height: 200px;
  margin: 12px 0 18px;
  display: grid;
  place-items: center;
  border-radius: 18px;
  background: var(--primary-faint);
  font-size: 118px;
  font-weight: 900;
}

.tip-list {
  display: grid;
  gap: 12px;
  margin-top: 12px;
}

.tip-list div {
  min-height: 32px;
  padding: 8px 12px;
  border-radius: 8px;
  color: var(--muted);
  background: var(--primary-soft);
  font-size: 13px;
}

.tip-list span {
  margin-right: 10px;
  color: var(--primary);
  font-weight: 800;
}

.writing-panel {
  max-width: 760px;
}

.practice-header {
  height: 50px;
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.header-actions {
  display: flex;
  gap: 10px;
}

.save-button {
  padding: 0 16px;
  border: 0;
  border-radius: 12px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  color: #fff;
  background: var(--primary);
  font-weight: 700;
  cursor: pointer;
}

.save-button:disabled {
  cursor: wait;
  opacity: 0.65;
}

.ghost-button {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.ghost-button.green {
  color: var(--green);
  background: #def8ed;
}

.toolbar {
  height: 52px;
  padding: 0 16px;
  display: flex;
  align-items: center;
  gap: 12px;
  border: 1px solid var(--line);
  background: #fff;
}

.tool {
  width: 46px;
  height: 42px;
  border: 0;
  border-radius: 10px;
  color: var(--muted);
  background: #f1eff5;
}

.tool.active {
  color: var(--primary);
  background: var(--primary-soft);
}

.color-dot {
  width: 20px;
  height: 20px;
  border: 2px solid #fff;
  border-radius: 50%;
  box-shadow: 0 0 0 1px var(--line);
  cursor: pointer;
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.color-dot:hover {
  transform: scale(1.12);
}

.color-dot.selected {
  transform: scale(1.28);
  box-shadow: 0 0 0 2px #fff, 0 0 0 4px var(--primary);
}

.canvas-wrap {
  position: relative;
  height: 484px;
  margin: 22px auto 12px;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: #fff;
  overflow: hidden;
}

.canvas-wrap.grid {
  background:
    linear-gradient(90deg, transparent calc(50% - 5px), #ebe7f4 calc(50% - 5px), #ebe7f4 calc(50% + 5px), transparent calc(50% + 5px)),
    linear-gradient(transparent calc(50% - 5px), #ebe7f4 calc(50% - 5px), #ebe7f4 calc(50% + 5px), transparent calc(50% + 5px)),
    #fff;
}

.reference-overlay {
  position: absolute;
  inset: 0;
  display: grid;
  place-items: center;
  color: rgb(143, 99, 244);
  font-size: 260px;
  font-weight: 900;
  pointer-events: none;
}

canvas {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  touch-action: none;
}

.ai-panel {
  min-height: 130px;
  padding: 18px;
  border-radius: 16px;
  background: var(--primary-soft);
}

.ai-panel h3 {
  margin: 0 0 10px;
  color: var(--primary);
}
</style>
