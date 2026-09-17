import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const routes = [
  { path: '/', redirect: '/home' },
  { path: '/login', name: 'login', component: () => import('../views/auth/LoginView.vue'), meta: { public: true } },
  { path: '/forgot-password', name: 'forgot-password', component: () => import('../views/auth/ForgotPasswordView.vue'), meta: { public: true } },
  {
    path: '/',
    component: () => import('../layouts/AppLayout.vue'),
    children: [
      { path: 'home', name: 'home', component: () => import('../views/HomeView.vue') },
      { path: 'courses', name: 'courses', component: () => import('../views/course/CourseListView.vue') },
      { path: 'courses/filter', name: 'course-filter', component: () => import('../views/course/CourseFilterView.vue') },
      { path: 'courses/:id/reviews', name: 'course-reviews', component: () => import('../views/course/CourseReviewsView.vue') },
      { path: 'courses/:id', name: 'course-detail', component: () => import('../views/course/CourseDetailView.vue') },
      { path: 'video/:lessonId', name: 'video', component: () => import('../views/course/VideoLessonView.vue') },
      { path: 'practice/course/:courseId/:targetChar', name: 'course-practice', component: () => import('../views/practice/PracticeView.vue') },
      { path: 'practice/:lessonId', name: 'practice', component: () => import('../views/practice/PracticeView.vue') },
      { path: 'notebook', name: 'notebook', component: () => import('../views/notebook/NotebookView.vue') },
      { path: 'works', name: 'works', component: () => import('../views/work/WorksView.vue') },
      { path: 'profile', name: 'profile', component: () => import('../views/profile/ProfileView.vue') },
      { path: 'messages', name: 'messages', component: () => import('../views/profile/MessagesView.vue') },
      { path: 'chat/:conversationId?', name: 'chat', component: () => import('../views/profile/ChatView.vue') },
      { path: 'assignments', name: 'assignments', component: () => import('../views/profile/AssignmentsView.vue') },
      { path: 'correction', name: 'correction', component: () => import('../views/profile/CorrectionView.vue') },
      { path: 'settings', name: 'settings', component: () => import('../views/settings/SettingsView.vue') },
      { path: 'community', name: 'community', component: () => import('../views/community/CommunityView.vue') },
      { path: 'shop', name: 'shop', component: () => import('../views/shop/ShopView.vue'), meta: { shopLayout: true } },
      { path: 'settings/about', name: 'about', component: () => import('../views/settings/AboutView.vue') },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to) => {
  const auth = useAuthStore()
  if (!to.meta.public && !auth.isLoggedIn) {
    return '/login'
  }
})

export default router
