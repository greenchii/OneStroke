<script setup>
defineProps({
  course: {
    type: Object,
    required: true,
  },
})
</script>

<template>
  <router-link class="glyph-card course-card" :to="`/courses/${course.id}`">
    <div class="glyph-card__top" :class="course.color">{{ course.glyph }}</div>
    <div class="glyph-card__body">
      <p class="glyph-card__title">{{ course.title }}</p>
      <p class="glyph-card__meta">{{ course.level }} · {{ course.lessons }}课 · 已学{{ course.learned }}课</p>
      <div class="progress-line">
        <span :style="{ width: `${Math.round((course.learned / course.lessons) * 100)}%` }"></span>
      </div>
    </div>
  </router-link>
</template>

<style scoped>
.course-card {
  display: block;
  transition: transform 0.2s ease, box-shadow 0.2s ease;
}

.course-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 20px 38px rgba(126, 94, 208, 0.18);
}
</style>
