<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Upload, Grid, Picture } from '@element-plus/icons-vue'
import { listWorks, uploadWork } from '../../api/work'
import ContentState from '../../components/ContentState.vue'

const works = ref([])
const loading = ref(true)
const error = ref('')
const dialogVisible = ref(false)
const title = ref('')

async function loadWorks() {
  loading.value = true
  error.value = ''
  try {
    works.value = await listWorks()
  } catch (requestError) {
    error.value = requestError.message
  } finally {
    loading.value = false
  }
}

async function saveWork() {
  if (!title.value.trim()) {
    ElMessage.warning('请输入作品标题')
    return
  }
  try {
    const work = await uploadWork({
      title: title.value.trim(),
      image: 'https://images.unsplash.com/photo-1616593969747-4797dc75033e?auto=format&fit=crop&w=800&q=80',
    })
    works.value.unshift(work)
    title.value = ''
    dialogVisible.value = false
    ElMessage.success('作品已保存')
  } catch (error) {
    ElMessage.error(error.message)
  }
}

onMounted(loadWorks)
</script>

<template>
  <div class="works-page">
    <header class="works-top">
      <h1 class="page-title">我的作品集</h1>
      <div>
        <button class="ghost-button"><el-icon><Grid /></el-icon> 网格视图</button>
        <button class="primary-button" @click="dialogVisible = true"><el-icon><Upload /></el-icon> 上传作品</button>
      </div>
    </header>
    <div v-if="loading" class="works-state">
      <ContentState status="loading" />
    </div>
    <div v-else-if="error" class="works-state">
      <ContentState
        status="error"
        :icon="Picture"
        title="作品加载失败"
        :description="error"
        action-text="重新加载"
        @action="loadWorks"
      />
    </div>
    <div v-else-if="!works.length" class="works-state">
      <ContentState
        status="empty"
        :icon="Picture"
        title="还没有作品"
        description="上传你的第一幅书法作品，建立专属作品集"
        action-text="上传第一幅作品"
        @action="dialogVisible = true"
      />
    </div>
    <section v-else class="works-grid">
      <article v-for="work in works" :key="work.id" class="work-card">
        <img :src="work.image" :alt="work.title" />
        <div>
          <strong>{{ work.title }}</strong>
          <span>♡ {{ work.likes }}</span>
        </div>
      </article>
    </section>

    <el-dialog v-model="dialogVisible" title="上传作品" width="420px">
      <el-form label-position="top">
        <el-form-item label="作品标题">
          <el-input v-model="title" placeholder="例如：永字八法练习" />
        </el-form-item>
        <el-form-item label="作品图片">
          <el-upload drag action="#" :auto-upload="false">
            <el-icon><Upload /></el-icon>
            <div>拖拽图片到这里，或点击选择</div>
          </el-upload>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveWork">保存作品</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.works-page {
  margin: -24px -24px -40px;
  min-height: 100vh;
  background: #fff;
}

.works-top {
  height: 82px;
  padding: 0 24px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  border: 1px solid var(--line);
}

.works-top div {
  display: flex;
  gap: 10px;
}

.works-grid {
  padding: 16px;
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.works-state {
  min-height: calc(100vh - 170px);
  display: grid;
  place-items: center;
  padding: 36px 20px;
  background:
    radial-gradient(circle at 50% 42%, rgba(139, 100, 244, 0.06), transparent 34%),
    #fff;
}

.work-card {
  overflow: hidden;
  border-radius: 14px;
  background: #fff;
  box-shadow: var(--shadow);
}

.work-card img {
  width: 100%;
  height: 190px;
  object-fit: cover;
}

.work-card div {
  min-height: 48px;
  padding: 12px 14px;
  display: flex;
  justify-content: space-between;
}

.work-card span {
  color: #f25ca2;
}
</style>
