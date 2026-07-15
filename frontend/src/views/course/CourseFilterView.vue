<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import CourseCard from '../../components/CourseCard.vue'
import { listCourses } from '../../api/course'

const categories = ['全部', '楷书', '行书', '隶书', '草书', '篆书']
const courses = ref([])

const filters = reactive({
  style: '全部',
  level: '不限',
  age: '不限',
  progress: '不限',
})

const filteredCourses = computed(() => {
  return courses.value.filter((course) => {
    const styleOk = filters.style === '全部' || course.style === filters.style
    const levelOk = filters.level === '不限' || course.level === filters.level
    const ageOk = filters.age === '不限' || course.age === filters.age
    const progressOk = filters.progress === '不限' || (filters.progress === '已开始' ? course.learned > 0 : course.learned === 0)
    return styleOk && levelOk && ageOk && progressOk
  })
})

function reset() {
  filters.style = '全部'
  filters.level = '不限'
  filters.age = '不限'
  filters.progress = '不限'
}

onMounted(async () => {
  try {
    courses.value = await listCourses()
  } catch (error) {
    ElMessage.error(error.message)
  }
})
</script>

<template>
  <div class="filter-page">
    <header class="filter-header">
      <div>
        <h1 class="page-title">课程筛选</h1>
        <p class="muted">按书体、难度、年龄和学习状态筛选适合的课程。</p>
      </div>
      <router-link class="ghost-button" to="/courses">返回课程中心</router-link>
    </header>

    <div class="filter-layout">
      <aside class="card filter-panel">
        <h2>筛选条件</h2>
        <label>
          <span>书体</span>
          <el-select v-model="filters.style">
            <el-option v-for="category in categories" :key="category" :label="category" :value="category" />
          </el-select>
        </label>
        <label>
          <span>难度</span>
          <el-select v-model="filters.level">
            <el-option label="不限" value="不限" />
            <el-option label="入门级" value="入门级" />
            <el-option label="初级" value="初级" />
            <el-option label="中级" value="中级" />
            <el-option label="进阶级" value="进阶级" />
            <el-option label="高级" value="高级" />
          </el-select>
        </label>
        <label>
          <span>适合年龄</span>
          <el-select v-model="filters.age">
            <el-option label="不限" value="不限" />
            <el-option label="6-12岁" value="6-12岁" />
            <el-option label="10-15岁" value="10-15岁" />
            <el-option label="12岁以上" value="12岁以上" />
          </el-select>
        </label>
        <label>
          <span>学习状态</span>
          <el-select v-model="filters.progress">
            <el-option label="不限" value="不限" />
            <el-option label="已开始" value="已开始" />
            <el-option label="未开始" value="未开始" />
          </el-select>
        </label>
        <button class="ghost-button" @click="reset">重置筛选</button>
      </aside>

      <section>
        <div class="result-bar">
          <strong>筛选结果</strong>
          <span>{{ filteredCourses.length }} 门课程</span>
        </div>
        <div class="course-grid">
          <CourseCard v-for="course in filteredCourses" :key="course.id" :course="course" />
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.filter-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}

.filter-layout {
  display: grid;
  grid-template-columns: 280px 1fr;
  gap: 18px;
}

.filter-panel {
  padding: 20px;
  align-self: start;
}

.filter-panel h2 {
  margin: 0 0 18px;
}

.filter-panel label {
  display: grid;
  gap: 8px;
  margin-bottom: 16px;
  color: var(--muted);
  font-weight: 700;
}

.filter-panel .el-select {
  width: 100%;
}

.result-bar {
  height: 54px;
  padding: 0 18px;
  margin-bottom: 16px;
  border-radius: 16px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: #fff;
}

.result-bar span {
  color: var(--primary);
}

.course-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
}
</style>
