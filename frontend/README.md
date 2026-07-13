# 一笔一划 Frontend

Vue3 前端 MVP，页面按 `OtherResource/书法课程软件` 的 Pixso 导出图拆分实现。

## 启动

```bash
npm install
npm run dev
```

默认开发地址：

```text
http://127.0.0.1:5173
```

## 构建

```bash
npm run build
```

## 当前说明

- 登录页使用本地假登录，任意账号密码可进入首页。
- 找回密码、课程筛选、视频授课、评价评论、消息、聊天、作业、批改、设置已经作为前端页面完成。
- 数据来自 `src/mock`。
- `src/api` 已预留后端接口边界，后续联调 Spring Boot 时替换为 Axios 请求。
- 商城、聊天、消息、作业批改暂不进入本周 MVP 主线。
