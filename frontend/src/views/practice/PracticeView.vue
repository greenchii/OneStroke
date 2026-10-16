<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ArrowLeft, Check, EditPen, Delete, RefreshLeft, Grid, View } from '@element-plus/icons-vue'
import { getCalligraphyCourseDetail, listCourses, listLessons } from '../../api/course'
import {
  createPracticeEvaluation,
  createPracticeRecord,
  getPracticeEvaluation,
  getPracticeTips,
  openPracticeEvaluationAsset,
  updatePracticeRecord,
  uploadPracticeImage,
} from '../../api/practice'
import { savePracticeSession } from './practiceSave'
import { resolvePracticeLesson } from './practiceLesson'
import {
  buildPracticeEvaluationAnnotationMarkers,
  buildPracticeEvaluationPayload,
  buildPracticeEvaluationPresentation,
  buildPracticeEvaluationProgress,
  buildPracticeRecordContext,
  buildStrokePoint,
  endStrokeCapture,
  enforcePracticeImageLimit,
  getPracticeEvaluationErrorAction,
  serializeStrokeGroups,
  strokesToWhiteDarkPngFile,
} from './practiceEvaluation'
import { createPracticeEvaluationMonitor } from './practiceEvaluationMonitor'
import { streamPracticeEvaluation } from './practiceEvaluationStream'
import { resolveCalligraphyTips } from './calligraphyTipsData'

const route = useRoute()
const lessons = ref([])
const courseCharacters = ref([])
const practiceTips = ref([])
const colors = ['#241f36', '#ee3f4d', '#18bfa5', '#8f63f4']
const lesson = computed(() => resolvePracticeLesson(lessons.value, route.params.lessonId) || {
  id: route.params.lessonId || `${route.params.courseId}:${route.params.targetChar}`,
  title: '未找到该练习',
  lessonLabel: '课程信息不可用',
  glyph: '',
  calligrapherLabel: '课程字帖',
})
const courseModeLesson = computed(() => {
  if (!route.params.courseId || !route.params.targetChar) return null
  return courseCharacters.value.find((item) => item.glyph === route.params.targetChar) || null
})
const activeLesson = computed(() => courseModeLesson.value || lesson.value)
const activeTips = computed(() => {
  const specific = resolveCalligraphyTips({
    targetChar: activeLesson.value?.glyph,
    courseId: activeLesson.value?.modelCourseId || route.params.courseId,
    styleId: activeLesson.value?.targetStyleId,
  })
  if (specific && specific.length > 0) {
    return specific
  }
  return practiceTips.value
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
const aiStatus = ref('idle')
const aiTaskId = ref('')
const aiResult = ref(null)
const aiError = ref('')
const strokeGroups = ref([])
const currentStroke = ref(null)
const strokeStartTime = ref(0)
let evaluationMonitor = null

const aiPresentation = computed(() => buildPracticeEvaluationPresentation(aiResult.value))
const aiProgress = computed(() => buildPracticeEvaluationProgress(aiResult.value))
const maskAssets = computed(() => aiPresentation.value.showSegmentation ? aiResult.value?.result?.mask_assets || {} : {})
const overlayUrl = computed(() => aiPresentation.value.showSegmentation ? aiResult.value?.result?.overlay_url || '' : '')
const alignmentOverlayUrl = computed(() => aiPresentation.value.showSegmentation ? aiResult.value?.result?.alignment_overlay_url || '' : '')
const feedbackList = computed(() => aiPresentation.value.hasFeedback ? aiPresentation.value.feedback : [])
const hasAnalysisVisual = computed(() => Boolean(overlayUrl.value || alignmentOverlayUrl.value || Object.keys(maskAssets.value).length))
const annotationMarkers = computed(() => buildPracticeEvaluationAnnotationMarkers(aiResult.value, {
  width: canvasRef.value?.width || 1024,
  height: canvasRef.value?.height || 1024,
}))
const strokesJson = computed(() => serializeStrokeGroups(strokeGroups.value))

function getPoint(event) {
  const rect = canvasRef.value.getBoundingClientRect()
  return { x: event.clientX - rect.left, y: event.clientY - rect.top }
}

function startDraw(event) {
  drawing.value = true
  strokeStartTime.value = event.timeStamp || performance.now()
  const point = getPoint(event)
  currentStroke.value = [buildStrokePoint(event, canvasRef.value, strokeStartTime.value)]
  ctx.value.beginPath()
  ctx.value.moveTo(point.x, point.y)
}

function draw(event) {
  if (!drawing.value) return
  const point = getPoint(event)
  currentStroke.value?.push(buildStrokePoint(event, canvasRef.value, strokeStartTime.value))
  ctx.value.lineWidth = penSize.value
  ctx.value.lineCap = 'round'
  ctx.value.lineJoin = 'round'
  ctx.value.strokeStyle = color.value
  ctx.value.lineTo(point.x, point.y)
  ctx.value.stroke()
}

function stopDraw() {
  const next = endStrokeCapture(
    strokeGroups.value,
    drawing.value ? currentStroke.value : null,
  )
  strokeGroups.value = next.strokeGroups
  currentStroke.value = next.currentStroke
  drawing.value = next.drawing
}

function cancelDraw() {
  const next = endStrokeCapture(strokeGroups.value, currentStroke.value, { cancelled: true })
  strokeGroups.value = next.strokeGroups
  currentStroke.value = next.currentStroke
  drawing.value = next.drawing
}

function clearCanvas() {
  ctx.value.clearRect(0, 0, canvasRef.value.width, canvasRef.value.height)
  const next = endStrokeCapture([], null, { cancelled: true })
  strokeGroups.value = next.strokeGroups
  currentStroke.value = next.currentStroke
  drawing.value = next.drawing
}

function canvasToPngFile() {
  return strokesToWhiteDarkPngFile(canvasRef.value, strokeGroups.value, `practice-${activeLesson.value.id}.png`)
    .then((file) => enforcePracticeImageLimit(file))
}

function stopEvaluationMonitor() {
  evaluationMonitor?.stop()
  evaluationMonitor = null
}

function applyEvaluation(evaluation) {
  aiResult.value = evaluation
  if (evaluation.status === 'succeeded') {
    aiStatus.value = 'succeeded'
    aiError.value = ''
    return
  }
  if (evaluation.status === 'failed') {
    aiStatus.value = 'failed'
    aiError.value = evaluation.error_message || 'AI 分析失败，可重新分析'
    return
  }
  aiStatus.value = 'analyzing'
}

function evaluationPayload(imageFile, recordId) {
  return buildPracticeEvaluationPayload({
    image: imageFile,
    recordId,
    lesson: activeLesson.value,
    canvas: canvasRef.value,
    strokesJson: strokesJson.value,
  })
}

function applyEvaluationError(error) {
  const action = getPracticeEvaluationErrorAction(error)
  aiStatus.value = action.status
  aiError.value = action.message

  if (action.stopPolling) {
    stopEvaluationMonitor()
  }
}

async function startEvaluation(imageFile, recordId) {
  stopEvaluationMonitor()
  aiStatus.value = 'analyzing'
  aiError.value = ''
  aiResult.value = null
  try {
    const task = await createPracticeEvaluation(evaluationPayload(imageFile, recordId))
    aiTaskId.value = task.task_id
    evaluationMonitor = createPracticeEvaluationMonitor({
      taskId: task.task_id,
      stream: streamPracticeEvaluation,
      getLatest: getPracticeEvaluation,
      onEvaluation: applyEvaluation,
      onError: applyEvaluationError,
    })
    void evaluationMonitor.start()
  } catch (error) {
    applyEvaluationError(error)
  }
}

async function retryEvaluation() {
  if (!savedRecordId.value || saving.value || aiStatus.value === 'analyzing') return
  try {
    const imageFile = await canvasToPngFile()
    await startEvaluation(imageFile, savedRecordId.value)
  } catch (error) {
    applyEvaluationError(error)
  }
}

async function openOverlayAsset() {
  if (!overlayUrl.value) return
  try {
    await openPracticeEvaluationAsset(overlayUrl.value)
  } catch (error) {
    ElMessage.error(error.message || '叠加标注打开失败')
  }
}

async function openAlignmentOverlayAsset() {
  if (!alignmentOverlayUrl.value) return
  try {
    await openPracticeEvaluationAsset(alignmentOverlayUrl.value)
  } catch (error) {
    ElMessage.error(error.message || '对齐叠图打开失败')
  }
}

async function savePractice() {
  if (saving.value) return
  saving.value = true
  try {
    const imageFile = await canvasToPngFile()
    const uploaded = await uploadPracticeImage(imageFile)
    const feedback = `“${activeLesson.value.glyph}”字整体结构较稳，建议横画保持平稳，竖钩收笔更果断。`
    const payload = {
      title: `${activeLesson.value.glyph}字练习`,
      date: new Date().toLocaleDateString('zh-CN'),
      course: activeLesson.value.title,
      image: uploaded.url,
      summary: `完成“${activeLesson.value.glyph}”字临摹练习。`,
      teacherComment: feedback,
      ...buildPracticeRecordContext({
        lesson: activeLesson.value,
        canvas: canvasRef.value,
        strokesJson: strokesJson.value,
      }),
    }
    const record = await savePracticeSession({
      recordId: savedRecordId.value,
      payload,
      create: createPracticeRecord,
      update: updatePracticeRecord,
    })
    savedRecordId.value = record.id
    await startEvaluation(imageFile, record.id)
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
    const tipsPromise = getPracticeTips()
    if (route.params.courseId) {
      const detail = await getCalligraphyCourseDetail(route.params.courseId)
      courseCharacters.value = (detail.characters || []).map((item, index) => ({
        id: `${detail.course_id}:${item.target_char}`,
        title: `${detail.display_name} · ${item.target_char}`,
        lessonLabel: `第 ${index + 1} 字`,
        glyph: item.target_char,
        calligrapherLabel: detail.display_name,
        targetStyleId: detail.style_id,
        modelCourseId: detail.course_id,
        referenceImageUrl: item.reference_asset_url || `/references/${detail.course_id}/${encodeURIComponent(item.target_char)}.png`,
      }))
      if (!courseCharacters.value.some((item) => item.glyph === route.params.targetChar)) {
        ElMessage.error('当前字不属于该课程，已禁止练习')
      }
    } else {
      const courses = await listCourses()
      const lessonGroups = await Promise.all(courses.map((course) => listLessons(course.id)))
      lessons.value = lessonGroups.flat()
    }
    practiceTips.value = await tipsPromise
  } catch (error) {
    ElMessage.error(error.message)
  }
})

onBeforeUnmount(() => {
  stopEvaluationMonitor()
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
      <p class="muted">{{ activeLesson.calligrapherLabel || '课程字帖' }} · {{ activeLesson.lessonLabel || activeLesson.title }}</p>
      <div class="divider"></div>
      <strong>当前练习字: {{ activeLesson.glyph }}</strong>
      <div class="reference-glyph">
        <img
          v-if="activeLesson.referenceImageUrl"
          :src="activeLesson.referenceImageUrl"
          :alt="activeLesson.glyph"
          class="reference-glyph-img"
        />
        <template v-else>{{ activeLesson.glyph }}</template>
      </div>
      <strong>笔法要点</strong>
      <div class="tip-list">
        <div v-for="(tip, index) in activeTips" :key="`${activeLesson.glyph}-${index}`"><span>tp</span>{{ index + 1 }} {{ tip }}</div>
      </div>
    </aside>

    <section class="writing-panel">
      <header class="practice-header">
        <h1>书写区域</h1>
        <div class="header-actions">
          <button class="save-button" :disabled="saving || !activeLesson.glyph" @click="savePractice">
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
        <div v-if="showReference" class="reference-overlay" :style="{ opacity: referenceOpacity / 100 }">
          <img
            v-if="activeLesson.referenceImageUrl"
            :src="activeLesson.referenceImageUrl"
            :alt="activeLesson.glyph"
            class="reference-overlay-img"
          />
          <template v-else>{{ activeLesson.glyph }}</template>
        </div>
        <canvas
          ref="canvasRef"
          @pointerdown="startDraw"
          @pointermove="draw"
          @pointerup="stopDraw"
          @pointerleave="stopDraw"
          @pointercancel="cancelDraw"
        ></canvas>
      </div>
    </section>
    <aside class="ai-panel">
        <div class="ai-panel-head">
          <h3>AI 保存后分析</h3>
          <div class="ai-panel-summary">
            <div
              v-if="aiPresentation.structureScoreLabel"
              class="score-highlight"
              :class="`score-highlight--${aiPresentation.structureScoreTone}`"
            >
              <span>参考结构匹配度</span>
              <strong>{{ aiPresentation.structureScoreLabel }}</strong>
            </div>
          </div>
        </div>
        <p v-if="aiStatus === 'idle'">保存练字后，系统会创建 AI 分析任务并展示标注结果。</p>
        <p v-else-if="aiStatus === 'analyzing'">{{ aiProgress }}。练习记录已保存，可以继续修改后再次保存。</p>
        <template v-else-if="aiStatus === 'succeeded'">
          <p v-if="aiError">{{ aiError }}</p>
          <div v-if="aiStatus === 'succeeded'" class="analysis-meta">
            <span>{{ aiPresentation.modelVersionLabel }}</span>
            <span>{{ aiPresentation.schemaVersionLabel }}</span>
            <span v-if="aiPresentation.feedbackSource === 'deterministic'">规则反馈</span>
            <span v-else-if="aiPresentation.feedbackSource === 'llm'">AI 润色反馈</span>
          </div>
          <p v-else>已生成本次练习的标注结果。</p>
          <div class="analysis-actions">
            <button v-if="overlayUrl" class="analysis-link" type="button" @click="openOverlayAsset">查看分割叠图</button>
            <button v-if="alignmentOverlayUrl" class="analysis-link" type="button" @click="openAlignmentOverlayAsset">查看对齐叠图</button>
          </div>
          <div v-if="annotationMarkers.length" class="annotation-preview">
            <div class="annotation-preview__canvas">
              <div
                v-for="marker in annotationMarkers"
                :key="marker.key"
                class="annotation-marker"
                :class="`annotation-marker--${marker.severity}`"
                :style="{ left: marker.left, top: marker.top }"
              >
                <span class="annotation-dot"></span>
                <span class="annotation-label">{{ marker.label }}</span>
              </div>
            </div>
          </div>
          <div v-if="hasAnalysisVisual" class="mask-list">
            <a
              v-for="(url, name) in maskAssets"
              :key="name"
              :href="url"
              target="_blank"
              rel="noreferrer"
            >{{ name }}</a>
          </div>
          <div v-if="aiPresentation.llmText" class="llm-feedback-panel">
            <div class="llm-feedback-header">🤖 DeepSeek 智能导师点评</div>
            <div class="llm-feedback-body">{{ aiPresentation.llmText }}</div>
          </div>
          <ul v-if="feedbackList.length" class="feedback-list">
            <li v-for="item in feedbackList" :key="item.title || item.type || item.message">
              <strong v-if="item.title">{{ item.title }}</strong>
              <span>{{ item.message }}</span>
              <em v-if="item.action">{{ item.action }}</em>
            </li>
          </ul>
          <p v-else class="analysis-empty">{{ aiPresentation.feedbackEmptyText }}</p>
          <p v-if="!aiPresentation.showScores" class="analysis-empty">v1 暂无可靠评分，已隐藏评分模块。</p>
          <p v-if="!aiPresentation.showNaturalLanguageFeedback" class="analysis-empty">当前模型不生成老师自然语言评语。</p>
          <p class="analysis-empty">参考结构匹配度不是考试成绩或专家审美评级，仅用于本次临摹结构反馈。</p>
        </template>
        <template v-else>
          <p>{{ aiError || 'AI 分析失败，可重新分析。练习记录已保存。' }}</p>
          <button class="retry-button" @click="retryEvaluation">重新分析</button>
        </template>
    </aside>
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
  grid-template-columns: 280px minmax(620px, 1fr) 360px;
  gap: 24px;
  align-items: stretch;
}

.reference-panel {
  padding: 4px 6px;
  min-height: 100%;
}

.reference-panel h2,
.practice-header h1 {
  margin: 0 0 10px;
  font-size: 20px;
}

.divider {
  height: 1px;
  margin: 48px 0 18px;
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

.reference-glyph-img {
  max-width: 85%;
  max-height: 85%;
  object-fit: contain;
  pointer-events: none;
  user-select: none;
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
  min-width: 0;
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
  width: min(100%, 72vh, 860px);
  aspect-ratio: 1 / 1;
  margin: 22px auto 0;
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

.reference-overlay-img {
  width: 100%;
  height: 100%;
  object-fit: contain;
  pointer-events: none;
  user-select: none;
}

canvas {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  touch-action: none;
}

.ai-panel {
  min-height: 0;
  padding: 18px;
  border-radius: 16px;
  background: var(--primary-soft);
}

.ai-panel h3 {
  margin: 0 0 10px;
  color: var(--primary);
}

.ai-panel-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 10px;
}

.ai-panel-head h3 {
  margin: 0;
}

.ai-panel-summary {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 10px;
  min-width: 0;
}

.analysis-link,
.mask-list a {
  display: inline-flex;
  align-items: center;
  min-height: 28px;
  padding: 0 10px;
  border-radius: 8px;
  color: var(--primary);
  background: #fff;
  font-weight: 700;
}

.analysis-link {
  border: 0;
  cursor: pointer;
}

.analysis-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.analysis-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin: 10px 0;
}

.score-highlight {
  min-width: 170px;
  min-height: 44px;
  padding: 6px 12px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  border: 1px solid rgba(143, 99, 244, 0.28);
  border-radius: 10px;
  background: #fff;
  box-shadow: 0 8px 20px rgba(143, 99, 244, 0.14);
}

.score-highlight span {
  color: var(--muted);
  font-size: 13px;
  font-weight: 800;
  white-space: nowrap;
}

.score-highlight strong {
  color: var(--primary);
  font-size: 28px;
  line-height: 1;
  font-weight: 900;
  white-space: nowrap;
}

.score-highlight--danger {
  border-color: rgba(238, 63, 77, 0.32);
  box-shadow: 0 8px 20px rgba(238, 63, 77, 0.14);
}

.score-highlight--danger strong {
  color: #ee3f4d;
}

.score-highlight--warning {
  border-color: rgba(245, 159, 0, 0.34);
  box-shadow: 0 8px 20px rgba(245, 159, 0, 0.14);
}

.score-highlight--warning strong {
  color: #f59f00;
}

.score-highlight--success {
  border-color: rgba(24, 191, 165, 0.32);
  box-shadow: 0 8px 20px rgba(24, 191, 165, 0.14);
}

.score-highlight--success strong {
  color: var(--green);
}

.analysis-meta span,
.analysis-empty {
  display: inline-flex;
  align-items: center;
  min-height: 26px;
  padding: 0 10px;
  border-radius: 8px;
  color: var(--muted);
  background: rgba(255, 255, 255, 0.72);
  font-size: 12px;
  font-weight: 700;
}

.analysis-empty {
  margin: 8px 8px 0 0;
}

.mask-list {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}

.annotation-preview {
  margin-top: 12px;
  padding: 10px;
  border: 1px solid rgba(143, 99, 244, 0.18);
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.68);
}

.annotation-preview__canvas {
  position: relative;
  min-height: 150px;
  border-radius: 10px;
  background:
    linear-gradient(90deg, transparent calc(50% - 4px), #eee9fb calc(50% - 4px), #eee9fb calc(50% + 4px), transparent calc(50% + 4px)),
    linear-gradient(0deg, transparent calc(50% - 4px), #eee9fb calc(50% - 4px), #eee9fb calc(50% + 4px), transparent calc(50% + 4px)),
    #fff;
  overflow: hidden;
}

.annotation-marker {
  position: absolute;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  max-width: 72%;
  transform: translate(-10px, -50%);
  pointer-events: none;
}

.annotation-dot {
  width: 12px;
  height: 12px;
  border: 3px solid #fff;
  border-radius: 50%;
  background: var(--primary);
  box-shadow: 0 0 0 3px rgba(143, 99, 244, 0.2);
}

.annotation-label {
  padding: 4px 8px;
  border-radius: 999px;
  color: var(--text);
  background: rgba(255, 255, 255, 0.92);
  font-size: 12px;
  font-weight: 700;
  white-space: nowrap;
  box-shadow: 0 8px 18px rgba(143, 99, 244, 0.14);
}

.annotation-marker--warning .annotation-dot {
  background: #ee3f4d;
  box-shadow: 0 0 0 3px rgba(238, 63, 77, 0.18);
}

.annotation-marker--success .annotation-dot {
  background: #18bfa5;
  box-shadow: 0 0 0 3px rgba(24, 191, 165, 0.18);
}

.llm-feedback-panel {
  margin: 14px 0 10px;
  padding: 12px 14px;
  background: #f0f4ff;
  border-left: 4px solid #4f46e5;
  border-radius: 8px;
}

.llm-feedback-header {
  font-weight: 700;
  color: #3730a3;
  margin-bottom: 6px;
  font-size: 13px;
}

.llm-feedback-body {
  font-size: 13px;
  line-height: 1.6;
  color: #1f2937;
  white-space: pre-wrap;
}

.feedback-list {
  margin: 12px 0 0;
  padding-left: 18px;
}

.feedback-list li {
  margin-bottom: 10px;
}

.feedback-list strong,
.feedback-list span,
.feedback-list em {
  display: block;
}

.feedback-list strong {
  margin-bottom: 2px;
  color: var(--text);
}

.feedback-list em {
  margin-top: 2px;
  color: var(--muted);
  font-style: normal;
}

.retry-button {
  min-height: 34px;
  padding: 0 14px;
  border: 0;
  border-radius: 10px;
  color: #fff;
  background: var(--primary);
  font-weight: 700;
  cursor: pointer;
}
</style>
