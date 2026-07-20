# 一笔一划 Web

项目由 Vue 3 前端和 Spring Boot 3 后端组成：

```text
Onestroke_web/
  frontend/   Vue 3 + Vite
  backend/    Spring Boot 3 + MyBatis + MySQL 8
```

## 环境要求

- Java 21 或更高版本
- Maven 3.9+
- Node.js 20+
- MySQL 8
- VS Code

## 首次运行

1. 用 VS Code 打开项目目录 `F:\OneStroke-main\Onestroke_web`。
2. 选择“终端 > 运行任务”。
3. 运行 `OneStroke: 初始化 MySQL`。
4. 根据 MySQL 提示输入本机 root 密码。

初始化会创建 `onestroke` 数据库，并执行：

```text
backend/src/main/resources/db/schema.sql
backend/src/main/resources/db/data.sql
```

注意：`schema.sql` 会删除并重建业务表。仅在首次初始化或需要重置开发数据时运行该任务。

## 日常前后端联调

在 VS Code 中选择“终端 > 运行任务 > `OneStroke: 前后端联调`”，然后在隐藏输入框中填写 MySQL root 密码。

任务会并行启动：

- 前端：<http://127.0.0.1:5173>
- 后端：<http://127.0.0.1:8080>
- 后端健康检查：<http://127.0.0.1:8080/actuator/health>

MySQL 密码只会放进本次后端进程的 `DB_PASSWORD` 环境变量，不会写入项目文件。

## 手动启动

后端：

```powershell
cd F:\OneStroke-main\Onestroke_web\backend
$env:DB_USERNAME = 'root'
$env:DB_PASSWORD = '你的 MySQL root 密码'
mvn spring-boot:run
```

前端：

```powershell
cd F:\OneStroke-main\Onestroke_web\frontend
npm install
npm run dev
```

开发环境中，Vite 会把 `/api` 请求代理到 `http://127.0.0.1:8080`。认证成功后，前端会自动携带 JWT。

## 阿里云 OSS 配置

文件上传接口使用环境变量读取 OSS 凭据和连接信息；不要把真实凭据写入项目文件或提交到仓库。启动后端前，在当前 PowerShell 会话中设置：

```powershell
$env:ALIYUN_OSS_ACCESS_KEY_ID = '<your-access-key-id>'
$env:ALIYUN_OSS_ACCESS_KEY_SECRET = '<your-access-key-secret>'
$env:ALIYUN_OSS_REGION = 'cn-shanghai'
$env:ALIYUN_OSS_ENDPOINT = 'oss-cn-shanghai.aliyuncs.com'
$env:ALIYUN_OSS_BUCKET = '2026summer'
$env:ALIYUN_OSS_PUBLIC_BASE_URL = 'https://2026summer.oss-cn-shanghai.aliyuncs.com/'
```

`POST /api/files` 仅接受 JPG、PNG 或 WebP 单文件，文件最大 10MB；`scene` 可选，默认值为 `work`。

在配置完整的测试会话中可执行真实 OSS 冒烟测试；测试会上传最小 PNG、确认公共 URL 可访问，并在 `finally` 中删除测试对象：

```powershell
cd F:\OneStroke-main\Onestroke_web\backend
mvn -Dtest=OssLiveSmokeTest test
```

未设置任一 OSS 环境变量时，该测试会被 JUnit 自动跳过。

## Postman 与消息联调

1. 导入 `docs/backend/postman/` 下的 10 个 `*.postman_collection.json`。
2. 另行导入 `OneStroke-Local.postman_environment.json`，并在右上角先选择 **OneStroke Local** 环境。
3. 运行“用户相关接口”中的登录；成功脚本会同时把 JWT 写入当前 Environment 和该 Collection。其他 Collection 通过 Environment 的 `token` 共享认证状态。

初始化数据库后可使用以下两套本地账号，密码均为 `123456`：

| 角色 | 账号 | 用户 |
| --- | --- | --- |
| student | `13800000000` | 小明同学 |
| teacher | `teacher01` | 王老师 |

消息与聊天 Collection 覆盖 14 个 REST 请求。图片消息需要先通过 `POST /api/files` 上传图片，再把返回的 URL 放入消息的 `image` 字段。

本地 STOMP 连接端点是 `ws://localhost:8080/ws`。在 STOMP `CONNECT` 帧中携带 `Authorization: Bearer <token>`，然后按需订阅 `/user/queue/chat`、`/user/queue/notifications`、`/user/queue/friends`。Postman Collection 只验证 REST，不原生验证这些 STOMP 推送；实时事件请使用支持 STOMP 的客户端或前端页面测试。

## 测试

```powershell
cd F:\OneStroke-main\Onestroke_web\frontend
npm test
npm run build

cd F:\OneStroke-main\Onestroke_web\backend
mvn test
```

社区和作业等尚未实现后端接口的页面暂时继续使用本地 Mock；消息、好友和聊天 REST 已由后端实现。

## 项目文档

- [后端目录结构说明](docs/backend/后端目录结构说明.md)
- [一笔一划接口文档 V1.0](docs/backend/一笔一划接口文档-V1.0.md)

接口文档中的“已实现”以当前 Spring Boot Controller 为准；“待实现”根据已经完成的前端页面和交互整理，供后续后端开发使用。
