<script setup>
import { computed } from 'vue'
import { useRoute } from 'vue-router'
import { courses } from '../../mock/courses'

const route = useRoute()
const course = computed(() => courses.find((item) => item.id === Number(route.params.id)) || courses[0])

const reviewItems = [
  {
    avatar: '乐',
    name: '王小乐',
    grade: '五年级',
    date: '2024.01.10',
    tag: '好评',
    stars: 5,
    content: '老师讲得很生动有趣，我家孩子特别喜欢！从零开始学，现在已经写得很好了。课程内容丰富，每节课都有新收获。',
  },
  {
    avatar: '雯',
    name: '李小雯',
    grade: '三年级',
    date: '2024.01.08',
    tag: '好评',
    stars: 5,
    content: '临摹功能很棒！对着范本练习让进步很快。笔记本功能也很实用，可以记录学习心得。',
  },
  {
    avatar: '明',
    name: 'user',
    grade: '',
    date: 'time',
    tag: 'course',
    stars: 1,
    content: 'text',
  },
  {
    avatar: '书',
    name: 'user',
    grade: '',
    date: 'time',
    tag: 'course',
    stars: 1,
    content: 'text',
  },
  {
    avatar: '墨',
    name: 'user',
    grade: '',
    date: 'time',
    tag: 'course',
    stars: 1,
    content: 'text',
  },
]
</script>

<template>
  <div class="review-page">
    <aside class="review-side">
      <h2>课程评分统计</h2>
      <section class="score-card">
        <strong>{{ course.rating }}</strong>
        <div class="stars">★★★★★</div>
        <p>基于 1,286 条评价</p>
        <div class="score-progress">
          <span>star</span>
          <div><b></b></div>
          <span>pct</span>
        </div>
      </section>

      <section class="tag-card">
        <h3>评价标签</h3>
        <span>tag&nbsp;&nbsp;count</span>
      </section>

      <section class="distribution-card">
        <h3>评分分布</h3>
        <div class="dist-row"><span>5星</span><div><b style="width: 90%"></b></div><em>270人</em></div>
        <div class="dist-row"><span>4星</span><div><b style="width: 72%"></b></div><em>68人</em></div>
        <div class="dist-row"><span>3星</span><div><b style="width: 36%"></b></div><em>25人</em></div>
      </section>
    </aside>

    <main class="review-main">
      <header class="review-list-header">
        <div>
          <router-link :to="`/courses/${course.id}`">‹ 返回课程</router-link>
          <h1>全部评价 (1,286条)</h1>
        </div>
        <button>按热度排序</button>
      </header>

      <article v-for="item in reviewItems" :key="`${item.name}-${item.date}-${item.avatar}`" class="review-card">
        <div class="review-avatar">{{ item.avatar }}</div>
        <div class="review-content">
          <div class="review-meta">
            <div>
              <strong>{{ item.name }} <span>{{ item.grade }}</span></strong>
              <p>{{ item.date }} · {{ item.tag }}</p>
            </div>
            <div class="small-stars">{{ '☆'.repeat(item.stars) }}</div>
          </div>
          <p class="review-text">{{ item.content }}</p>
          <div v-if="item.name === 'user'" class="review-actions">
            <button>有用</button>
            <a>回复</a>
          </div>
        </div>
      </article>
    </main>
  </div>
</template>

<style scoped>
.review-page {
  height: calc(100vh - 64px);
  overflow: hidden;
  display: grid;
  grid-template-columns: 320px 1fr;
  gap: 16px;
}

.review-side h2,
.review-list-header h1 {
  margin: 0 0 14px;
  font-size: 20px;
}

.score-card,
.tag-card,
.distribution-card,
.review-card {
  border-radius: 18px;
  background: #fff;
  box-shadow: var(--shadow);
}

.score-card {
  min-height: 190px;
  padding: 26px 18px;
  display: grid;
  justify-items: center;
}

.score-card strong {
  color: var(--text);
  font-size: 58px;
  line-height: 1;
}

.stars,
.small-stars {
  color: #ffb800;
  letter-spacing: 2px;
}

.score-card p {
  color: var(--muted);
  margin: 6px 0 14px;
}

.score-progress {
  width: 100%;
  display: grid;
  grid-template-columns: 34px 1fr 28px;
  align-items: center;
  gap: 8px;
  color: var(--muted);
  font-size: 12px;
}

.score-progress div,
.dist-row div {
  height: 6px;
  border-radius: 999px;
  background: #e7e3ee;
  overflow: hidden;
}

.score-progress b,
.dist-row b {
  display: block;
  width: 88%;
  height: 100%;
  border-radius: inherit;
  background: #ffc52d;
}

.tag-card {
  min-height: 90px;
  margin: 14px 0;
  padding: 18px;
}

.tag-card h3,
.distribution-card h3 {
  margin: 0 0 16px;
}

.tag-card span {
  display: inline-flex;
  padding: 8px 18px;
  border-radius: 999px;
  color: var(--primary);
  background: var(--primary-soft);
}

.distribution-card {
  min-height: 420px;
  padding: 18px;
}

.dist-row {
  display: grid;
  grid-template-columns: 32px 1fr 42px;
  align-items: center;
  gap: 8px;
  margin-bottom: 16px;
  color: var(--muted);
  font-size: 13px;
}

.dist-row em {
  font-style: normal;
  text-align: right;
}

.review-list-header {
  height: 46px;
  display: flex;
  justify-content: space-between;
  align-items: start;
}

.review-list-header a {
  display: inline-flex;
  margin-bottom: 2px;
  color: var(--primary);
  font-size: 13px;
}

.review-list-header button {
  border: 0;
  border-radius: 999px;
  padding: 9px 18px;
  color: var(--primary);
  background: var(--primary-soft);
}

.review-main {
  display: grid;
  gap: 14px;
  align-content: start;
}

.review-card {
  min-height: 96px;
  padding: 18px;
  display: grid;
  grid-template-columns: 42px 1fr;
  gap: 16px;
}

.review-avatar {
  width: 38px;
  height: 38px;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: var(--primary);
  background: var(--primary-soft);
  font-weight: 900;
}

.review-card:nth-of-type(2) .review-avatar {
  color: #ff5ea8;
  background: #ffeaf4;
}

.review-meta {
  display: flex;
  justify-content: space-between;
  gap: 12px;
}

.review-meta strong span {
  margin-left: 6px;
}

.review-meta p {
  margin: 2px 0 0;
  color: var(--muted);
  font-size: 12px;
}

.review-text {
  margin: 12px 0 0;
  color: var(--text);
}

.review-actions {
  margin-top: 12px;
  display: flex;
  gap: 18px;
  align-items: center;
}

.review-actions button {
  border: 0;
  border-radius: 999px;
  padding: 7px 16px;
  color: var(--primary);
  background: var(--primary-soft);
}

.review-actions a {
  color: var(--muted);
  font-size: 13px;
}
</style>
