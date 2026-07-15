<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { EditPen } from '@element-plus/icons-vue'
import { listPracticeRecords } from '../../api/practice'
import ContentState from '../../components/ContentState.vue'

const router = useRouter()
const notebookPages = ref([])
const selected = ref({ title: '', date: '', image: '', course: '', summary: '', teacherComment: '' })
const loading = ref(true)
const error = ref('')

async function loadPages() {
  loading.value = true
  error.value = ''
  try {
    notebookPages.value = await listPracticeRecords()
    if (notebookPages.value.length) selected.value = notebookPages.value[0]
  } catch (requestError) {
    error.value = requestError.message
  } finally {
    loading.value = false
  }
}

onMounted(loadPages)
</script>

<template>
  <div class="notebook-page">
    <header class="notebook-top">
      <h1 class="page-title">我的练字笔记本</h1>
      <button class="primary-button" @click="router.push('/practice/103')">+ 新建页面</button>
    </header>
    <div v-if="loading" class="notebook-state">
      <ContentState status="loading" />
    </div>
    <div v-else-if="error" class="notebook-state">
      <ContentState
        status="error"
        :icon="EditPen"
        title="笔记加载失败"
        :description="error"
        action-text="重新加载"
        @action="loadPages"
      />
    </div>
    <div v-else-if="!notebookPages.length" class="notebook-state">
      <ContentState
        status="empty"
        :icon="EditPen"
        title="还没有练字笔记"
        description="完成第一次临摹练习后，你的练习记录和老师评语会出现在这里"
        action-text="开始第一次练习"
        @action="router.push('/practice/103')"
      />
    </div>
    <div v-else class="notebook-layout">
      <aside class="page-list">
        <h3>我的页面</h3>
        <button v-for="page in notebookPages" :key="page.id" :class="{ active: selected.id === page.id }" @click="selected = page">
          <strong>{{ page.title }} {{ page.date }}</strong>
          <span>上午 · {{ page.course }}</span>
        </button>
      </aside>
      <section class="work-preview">
        <div class="preview-title">{{ selected.title }} {{ selected.date }}</div>
        <img :src="selected.image" :alt="selected.title" />
      </section>
      <aside class="note-detail">
        <span>{{ selected.course }}</span>
        <h3>今日心得</h3>
        <p>{{ selected.summary }}</p>
        <div class="teacher-comment">
          <strong>老师评语</strong>
          <p>{{ selected.teacherComment }}</p>
        </div>
        <div class="reference-box">
          <strong>参考范本</strong>
          <div class="reference-glyph-box">永</div>
          <div class="opacity-row">
            <p>透明度 50%</p>
            <div class="thin-progress"><span></span></div>
          </div>
        </div>
        <div class="hint-box">
          <strong>笔画提示</strong>
          <p>侧点、点的书写要劲秀有力</p>
        </div>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.notebook-page {
  margin: -24px -24px -40px;
  min-height: 100vh;
  background: #fff;
}

.notebook-top {
  height: 64px;
  padding: 0 24px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-bottom: 1px solid var(--line);
}

.notebook-layout {
  display: grid;
  grid-template-columns: 200px minmax(520px, 1fr) 428px;
  height: calc(100vh - 64px);
}

.notebook-state {
  min-height: calc(100vh - 128px);
  display: grid;
  place-items: center;
  padding: 36px 20px;
  background:
    radial-gradient(circle at 50% 42%, rgba(139, 100, 244, 0.06), transparent 34%),
    #fff;
}

.page-list {
  padding: 12px;
  border-right: 1px solid var(--line);
  overflow-y: auto;
}

.page-list h3 {
  margin: 0 0 10px;
}

.page-list button {
  width: 100%;
  min-height: 58px;
  margin-bottom: 10px;
  padding: 12px;
  border: 0;
  border-radius: 12px;
  display: grid;
  text-align: left;
  color: var(--text);
  background: #f3f2f5;
  cursor: pointer;
}

.page-list button.active {
  border: 2px solid var(--primary);
  background: var(--primary-soft);
}

.page-list span {
  color: var(--muted);
  font-size: 12px;
}

.work-preview {
  position: relative;
  overflow: hidden;
  background: linear-gradient(135deg, var(--primary), #7d62ee);
}

.preview-title {
  position: absolute;
  top: 18px;
  left: 20px;
  z-index: 1;
  color: #fff;
  font-weight: 800;
}

.work-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  filter: grayscale(1);
}

.note-detail {
  padding: 72px 22px 22px;
  background: #fbfffb;
}

.note-detail > span {
  float: right;
  color: var(--primary);
}

.note-detail h3 {
  margin-top: 0;
  color: var(--primary);
}

.teacher-comment,
.hint-box {
  margin: 22px 0;
  padding: 16px;
  border-radius: 12px;
  color: var(--primary);
  background: var(--primary-soft);
}

.reference-box {
  padding: 16px;
  border: 1px solid var(--line);
}

.reference-glyph-box {
  height: 160px;
  margin: 12px 0;
  border-radius: 12px;
  display: grid;
  place-items: center;
  background: #f5f5f7;
  font-size: 90px;
  font-weight: 900;
}

.opacity-row p {
  margin: 0 0 8px;
  color: var(--muted);
  font-size: 13px;
}

.thin-progress {
  height: 6px;
  border-radius: 999px;
  background: #e7e2ef;
  overflow: hidden;
}

.thin-progress span {
  display: block;
  width: 50%;
  height: 100%;
  border-radius: inherit;
  background: var(--primary);
}
</style>
