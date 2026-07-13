# 一笔一划 Web MVP

这是“一笔一划”Web 重构版本的前端 MVP，当前阶段聚焦 Vue3 前端搭建和 Pixso 核心页面还原。

## 技术栈

- Vue3
- Vite
- Vue Router
- Pinia
- Axios
- Element Plus
- SCSS

## 目录

```text
Onestroke_web/
  frontend/
    src/
      api/        # 预留后端接口封装，本周返回 Mock 数据
      components/ # 通用组件
      layouts/    # 应用布局
      mock/       # 本地 Mock 数据
      router/     # 前端路由
      stores/     # Pinia 状态
      styles/     # 全局样式
      views/      # 页面
```

## 启动

```bash
cd Onestroke_web/frontend
npm install
npm run dev
```

## 已完成页面

- `/login` 登录/注册页
- `/forgot-password` 找回密码占位页
- `/home` 首页/学习概览
- `/courses` 课程中心
- `/courses/filter` 课程筛选页
- `/courses/:id` 课程详情
- `/courses/:id/reviews` 评价评论页
- `/video/:lessonId` 视频授课页
- `/practice/:lessonId` 临摹练习页
- `/notebook` 练字笔记本
- `/works` 作品展示页
- `/profile` 个人主页
- `/messages` 消息通知页
- `/chat` 好友聊天页
- `/assignments` 作业布置与提交页
- `/correction` 作业批改详情页
- `/settings` 设置页
- `/community` 交流社区基础页
- `/settings/about` 隐私权限与关于我们占位页

## 当前 Mock 说明

本周前端先使用 `src/mock` 中的数据，`src/api` 已按后续 Spring Boot RESTful API 的边界拆分。

后端联调时优先替换：

- `api/auth.js`
- `api/course.js`
- `api/practice.js`
- `api/work.js`
- `api/checkin.js`
- `api/statistics.js`

页面组件不应直接调用 Mock 文件，后续应逐步改为只调用 `api` 层。

## 下周联调方向

- 创建 Spring Boot 后端工程。
- 完成用户注册、登录和 JWT 鉴权。
- 完成课程/字帖、练字记录、作品、打卡和统计接口。
- 将前端 Mock API 替换为 Axios 请求。
