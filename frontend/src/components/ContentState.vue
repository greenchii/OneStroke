<script setup>
defineProps({
  status: {
    type: String,
    required: true,
    validator: (value) => ['loading', 'empty', 'error'].includes(value),
  },
  icon: {
    type: [Object, Function, String],
    default: null,
  },
  title: {
    type: String,
    default: '',
  },
  description: {
    type: String,
    default: '',
  },
  actionText: {
    type: String,
    default: '',
  },
})

defineEmits(['action'])
</script>

<template>
  <section class="content-state" :class="`is-${status}`">
    <template v-if="status === 'loading'">
      <div class="content-state__spinner" aria-hidden="true"></div>
      <h2>正在加载</h2>
      <p>正在整理你的内容，请稍候...</p>
    </template>
    <template v-else>
      <div class="content-state__visual" aria-hidden="true">
        <span class="content-state__dot dot-one"></span>
        <span class="content-state__dot dot-two"></span>
        <el-icon v-if="icon"><component :is="icon" /></el-icon>
      </div>
      <h2>{{ title }}</h2>
      <p>{{ description }}</p>
      <button class="content-state__action" type="button" @click="$emit('action')">
        {{ actionText }}
      </button>
    </template>
  </section>
</template>

<style scoped>
.content-state {
  width: min(520px, calc(100% - 48px));
  padding: 52px 48px;
  border: 1px solid #eee9fb;
  border-radius: 28px;
  background: linear-gradient(180deg, #fff 0%, #fcfaff 100%);
  box-shadow: 0 20px 60px rgba(102, 78, 184, 0.08);
  text-align: center;
}

.content-state__visual {
  position: relative;
  width: 112px;
  height: 112px;
  margin: 0 auto 24px;
  border-radius: 34px;
  display: grid;
  place-items: center;
  color: #7f5cf1;
  background: linear-gradient(145deg, #f1eaff, #e3d7ff);
  transform: rotate(-3deg);
}

.content-state__visual :deep(.el-icon) {
  font-size: 52px;
  transform: rotate(3deg);
}

.content-state__dot {
  position: absolute;
  border-radius: 50%;
  background: #c8b5ff;
}

.dot-one {
  width: 13px;
  height: 13px;
  top: -9px;
  right: 4px;
}

.dot-two {
  width: 8px;
  height: 8px;
  bottom: 5px;
  left: -13px;
  background: #8fd9ee;
}

.content-state h2 {
  margin: 0 0 12px;
  color: #252039;
  font-size: 25px;
}

.content-state p {
  max-width: 390px;
  margin: 0 auto 26px;
  color: #8d86a1;
  line-height: 1.7;
}

.content-state__action {
  min-width: 176px;
  height: 46px;
  padding: 0 26px;
  border: 0;
  border-radius: 999px;
  color: #fff;
  background: linear-gradient(135deg, #6da8fa, #875bf1);
  box-shadow: 0 12px 28px rgba(123, 91, 234, 0.24);
  font-weight: 700;
  cursor: pointer;
}

.content-state__action:hover {
  transform: translateY(-1px);
  box-shadow: 0 15px 32px rgba(123, 91, 234, 0.3);
}

.is-error .content-state__visual {
  color: #e16b89;
  background: linear-gradient(145deg, #fff0f4, #ffe0e8);
}

.content-state__spinner {
  width: 42px;
  height: 42px;
  margin: 6px auto 24px;
  border: 4px solid #e9e0ff;
  border-top-color: #825cf2;
  border-radius: 50%;
  animation: spin 0.8s linear infinite;
}

@keyframes spin {
  to { transform: rotate(360deg); }
}
</style>
