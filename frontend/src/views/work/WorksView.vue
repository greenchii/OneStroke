<script setup>
import { ref } from 'vue'
import { Upload, Grid } from '@element-plus/icons-vue'
import { works } from '../../mock/works'

const dialogVisible = ref(false)
const title = ref('')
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
    <section class="works-grid">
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
        <el-button type="primary" @click="dialogVisible = false">保存到本地 Mock</el-button>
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
