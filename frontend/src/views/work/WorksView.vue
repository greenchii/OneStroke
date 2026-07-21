<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Upload, Grid, Picture } from '@element-plus/icons-vue'
import { deleteWork, listWorks, uploadWork } from '../../api/work'
import ContentState from '../../components/ContentState.vue'

const works = ref([])
const loading = ref(true)
const error = ref('')
const dialogVisible = ref(false)
const title = ref('')
const deletingId = ref(null)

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

async function removeWork(work) {
  try {
    await ElMessageBox.confirm(
      '删除后无法恢复，确认删除这幅作品吗？',
      '删除作品',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' },
    )
    deletingId.value = work.id
    await deleteWork(work.id)
    works.value = works.value.filter((item) => item.id !== work.id)
    ElMessage.success('删除成功')
  } catch (action) {
    if (action !== 'cancel' && action !== 'close') {
      ElMessage.error(action?.message || '删除失败')
    }
  } finally {
    deletingId.value = null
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
        <el-tooltip content="删除作品" placement="left">
          <button class="work-delete" :disabled="deletingId === work.id" aria-label="删除作品" @click="removeWork(work)">
            <el-icon><Delete /></el-icon>
          </button>
        </el-tooltip>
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
  position: relative;
  overflow: hidden;
  border-radius: 14px;
  background: #fff;
  box-shadow: var(--shadow);
}

.work-delete {
  position: absolute;
  top: 10px;
  right: 10px;
  z-index: 1;
  width: 34px;
  height: 34px;
  border: 1px solid rgba(255, 255, 255, 0.7);
  border-radius: 8px;
  display: grid;
  place-items: center;
  color: #d94a64;
  background: rgba(255, 255, 255, 0.9);
  box-shadow: 0 4px 12px rgba(31, 28, 43, 0.12);
  cursor: pointer;
}

.work-delete:hover {
  color: #fff;
  background: #d94a64;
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
