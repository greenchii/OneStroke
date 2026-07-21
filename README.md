# 一笔一划 Web

OneStroke 是一个面向书法学习与练字反馈的 Web 项目，包含课程学习、临摹练习、AI 批改、练字笔记、作品集、社区互动等模块。

项目采用前后端分离结构：

```text
Onestroke_web/
  frontend/   Vue 3 + Vite
  backend/    Spring Boot 3 + MyBatis + MySQL
```

## 项目功能

### 已完成页面

- 首页
- 课程列表页
- 视频课程学习页
- 课程学习笔记
- 问答互动区域
- 临摹练习页
- AI 实时批改展示区
- 我的练字笔记本
- 我的作品集
- 社区页面
- 消息/问答相关页面
- 个人中心
- 商城基础页面

### 当前已实现能力

- 用户登录与鉴权
- 课程、课时页面展示
- 视频学习页面 UI
- 临摹书写工具栏
- 颜色选择、笔画粗细调节、参考透明度调节
- 清除重写
- 保存练字记录
- 同一次练习内重复保存时更新同一条记录
- 我的练字笔记展示
- 我的作品集展示
- 练习记录删除
- 作品删除
- 本地文件上传与访问
- 前后端接口联调基础能力

## 技术栈

### 前端

- Vue 3
- Vite
- Vue Router
- Pinia
- Element Plus
- Axios
- Sass
- Vitest

### 后端

- Java 21
- Spring Boot 3
- Spring Security
- Spring WebSocket
- Spring Validation
- Spring Actuator
- MyBatis
- MySQL 8
- JWT
- Maven

## 环境要求

- Java 21+
- Maven 3.9+
- Node.js 20+
- MySQL 8+
- Git

## 快速启动

### 1. 克隆项目

```bash
git clone git@github.com:greenchii/OneStroke.git
cd OneStroke
```

### 2. 初始化数据库

本地需要先创建 MySQL 数据库：

```sql
CREATE DATABASE onestroke DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

项目数据库脚本位于：

```text
backend/src/main/resources/db/schema.sql
backend/src/main/resources/db/data.sql
```

可根据本地环境手动执行初始化脚本。

### 3. 启动后端

```powershell
cd backend

$env:DB_USERNAME = 'root'
$env:DB_PASSWORD = '你的 MySQL 密码'

mvn spring-boot:run
```

后端默认运行在：

```text
http://127.0.0.1:8080
```

健康检查地址：

```text
http://127.0.0.1:8080/actuator/health
```

### 4. 启动前端

```powershell
cd frontend
npm install
npm run dev
```

前端默认运行在：

```text
http://127.0.0.1:5173
```

开发环境中，Vite 会将 `/api` 请求代理到后端：

```text
http://127.0.0.1:8080
```

## 文件存储说明

当前项目不依赖 OSS，上传文件使用后端本地存储。

默认配置：

```yaml
app:
  storage:
    location: ${FILE_STORAGE_LOCATION:uploads}
    public-base-url: ${FILE_STORAGE_PUBLIC_BASE_URL:/uploads}
```

默认上传目录为：

```text
backend/uploads/
```

该目录已加入 `.gitignore`，不会提交到 GitHub。

如需部署到服务器，可通过环境变量指定文件存储目录：

```powershell
$env:FILE_STORAGE_LOCATION = 'D:\onestroke\uploads'
$env:FILE_STORAGE_PUBLIC_BASE_URL = '/uploads'
```

## 测试

### 前端测试

```powershell
cd frontend
npm test
npm run build
```

### 后端测试

```powershell
cd backend
mvn test
```

## 当前数据说明

目前项目中的部分页面仍使用测试数据或模拟数据，包括：

- 视频课程资源
- 课程内容
- 评论
- 社区帖子
- 问答互动
- 练字指导文案
- AI 批改评语

这些数据主要用于页面演示和流程验证。后续需要进一步确认正式数据来源，例如：

- 视频课程是否由团队录制
- 练字课程内容是否由书法老师整理
- AI 批改建议是否由大模型生成
- 社区、评论、问答是否接入真实用户数据
- 是否需要预置一批演示用种子数据

## 大模型接入待确认

临摹练习页目前已预留 AI 批改展示区域，但大模型接口能力仍需要继续确认。

需要确认的问题包括：

- 大模型是否只能识别用户写的字
- 是否能判断书写是否正确
- 是否能给出结构、笔画、重心、收笔等维度反馈
- 是否能输出评分
- 是否能生成老师评语
- 是否支持实时反馈
- 是否只能在保存练字后统一分析
- 前端应传图片、canvas 地址还是笔画轨迹数据
- 是否需要返回标注坐标或结构化问题列表

## 部署待确认

正式部署前还需要确认：

- 前端访问域名
- 后端 API 域名
- 是否启用 HTTPS
- 是否前后端同域部署
- 跨域配置
- 大模型服务地址
- 大模型接口鉴权方式
- 文件上传后的公网访问路径
- 服务器本地文件是否需要持久化挂载

## 项目状态

当前项目处于“前后端主体页面基本完成，进入接口联调、数据补充和部署准备阶段”。

短期重点：

1. 确认课程、视频、评论、练字指导等数据来源；
2. 确认大模型接口能力和返回格式；
3. 完成真实接口联调；
4. 完成域名和服务器部署；
5. 准备演示用数据；
6. 继续完善社区、消息、多端同步等功能。

## 项目文档

- [后端目录结构说明](docs/backend/后端目录结构说明.md)
- [一笔一划接口文档 V1.0](docs/backend/一笔一划接口文档-V1.0.md)

接口文档中的“已实现”以当前 Spring Boot Controller 为准；“待实现”根据已经完成的前端页面和交互整理，供后续后端开发使用。
