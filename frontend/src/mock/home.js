import { courses } from './courses'

export const homeData = {
  greeting: '早上好，小明同学！',
  subtitle: '今天也要努力练字哦～ 已连续打卡 28 天',
  recommend: {
    title: '永字八法入门精讲',
    meta: '第 3 课 · 竖钩笔法要领 · 共 8 课',
  },
  tasks: ['完成楷书练习 20 分钟', '观看视频课 第4节'],
  weeklyPercent: 78,
  courses: courses.slice(0, 2),
  activities: ['春节写福字', '书法大赛报名', '打卡21天挑战', '暑期集训营'],
  friends: [
    { name: '书法小达人', action: '刚刚完成了行书练习', badge: '天下第一行书' },
    { name: '墨香少年', action: '获得了楷书进阶勋章', badge: '结构均衡' },
    { name: '小书仙', action: '发布了作品《春》', badge: '新作品' },
  ],
  overview: {
    checkinDays: 28,
    studyHours: 126,
    level: 3,
    finished: 48,
    exp: 780,
    nextExp: 1000,
  },
}
