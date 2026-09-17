<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import CourseCard from '../../components/CourseCard.vue'
import { listCalligraphyCourses } from '../../api/course'
import { normalizeCalligraphyCourse } from './courseCatalog'

const categories = ['全部', '楷书', '行书', '隶书', '草书', '篆书']
const courses = ref([])

const filters = reactive({
  keyword: '',
  style: '全部',
  age: '适合年龄',
  sort: '排序方式',
})

const filteredCourses = computed(() => {
  const result = courses.value.filter((course) => {
    const keyword = filters.keyword.trim()
    const matchesKeyword = !keyword || course.title.includes(keyword) || course.teacher.includes(keyword)
    const matchesStyle = filters.style === '全部' || course.style === filters.style
    const matchesAge = filters.age === '适合年龄' || course.age === filters.age
    return matchesKeyword && matchesStyle && matchesAge
  })
  if (filters.sort === 'students') return result.toSorted((a, b) => b.students - a.students)
  if (filters.sort === 'rating') return result.toSorted((a, b) => b.rating - a.rating)
  return result
})

const hotCategories = ['楷书·欧体', '行书·王羲之', '草书入门', '硬笔行楷', '隶书汉简', '篆刻鉴赏']
const teachers = ['王书洁老师', '林翰墨老师']

onMounted(async () => {
  try {
    const coursePackages = await listCalligraphyCourses()
    courses.value = coursePackages.map(normalizeCalligraphyCourse)
  } catch (error) {
    ElMessage.error(error.message)
  }
})
</script>

<template>
  <div class="course-page split">
    <section>
      <div class="course-header">
        <h1 class="page-title">课程中心</h1>
        <div class="course-actions">
          <router-link class="ghost-button" to="/courses/filter">高级筛选</router-link>
          <el-input v-model="filters.keyword" class="course-search" placeholder="搜索课程..." clearable />
        </div>
      </div>
      <div class="category-tabs">
        <button v-for="category in categories" :key="category" :class="{ active: filters.style === category }" @click="filters.style = category">
          {{ category }}
        </button>
      </div>
      <div class="filter-row">
        <span>筛选：</span>
        <el-select v-model="filters.style" style="width: 120px">
          <el-option v-for="category in categories" :key="category" :label="category" :value="category" />
        </el-select>
        <el-select v-model="filters.age" style="width: 132px">
          <el-option label="适合年龄" value="适合年龄" />
          <el-option label="6-12岁" value="6-12岁" />
          <el-option label="10-15岁" value="10-15岁" />
          <el-option label="12岁以上" value="12岁以上" />
        </el-select>
        <el-select v-model="filters.sort" style="width: 132px">
          <el-option label="排序方式" value="排序方式" />
          <el-option label="学习人数" value="students" />
          <el-option label="评分最高" value="rating" />
        </el-select>
      </div>
      <div class="course-grid">
        <CourseCard v-for="course in filteredCourses" :key="course.id" :course="course" />
      </div>
    </section>
    <aside class="course-side">
      <h2 class="section-title">热门分类</h2>
      <div class="side-list">
        <router-link v-for="item in hotCategories" :key="item" to="/courses">{{ item }}<span>›</span></router-link>
      </div>
      <h2 class="section-title">明星讲师</h2>
      <div class="teacher-card" v-for="teacher in teachers" :key="teacher">
        <span></span>
        <div>
          <strong>{{ teacher }}</strong>
          <p>2680名学员</p>
        </div>
      </div>
      <h2 class="section-title">热搜关键词</h2>
      <div class="pill">tag</div>
    </aside>
  </div>
</template>

<style scoped>
.course-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.course-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.course-search {
  width: 260px;
}

.category-tabs,
.filter-row {
  margin: 28px 0 20px;
  display: flex;
  align-items: center;
  gap: 14px;
}

.category-tabs button {
  min-width: 72px;
  height: 36px;
  border: 1px solid var(--line);
  border-radius: 999px;
  color: var(--primary);
  background: #fff;
  cursor: pointer;
}

.category-tabs button.active {
  color: #fff;
  background: var(--primary);
}

.filter-row {
  margin-top: 0;
  color: var(--muted);
}

.course-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 18px;
}

.course-side {
  padding-top: 4px;
}

.side-list {
  display: grid;
  gap: 14px;
  margin-bottom: 24px;
}

.side-list a {
  height: 46px;
  padding: 0 18px;
  border-radius: 12px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: #fff;
  color: var(--text);
  font-weight: 700;
}

.teacher-card {
  height: 72px;
  margin-bottom: 12px;
  padding: 12px;
  display: flex;
  gap: 12px;
  align-items: center;
  border-radius: 14px;
  background: #fff;
}

.teacher-card span {
  width: 42px;
  height: 42px;
  border-radius: 50%;
  background: #d9c8ff;
}

.teacher-card p {
  margin: 2px 0 0;
  color: var(--muted);
  font-size: 12px;
}
</style>
