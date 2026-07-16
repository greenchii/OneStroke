# 阿里云 OSS 文件上传模块设计

## 目标

实现接口文档中的 `POST /api/files`，由 Spring Boot 后端接收图片并上传到阿里云 OSS，返回可供作品、练字、社区、聊天、作业和头像模块直接保存与展示的公共读稳定 URL。

本次同时修复当前 `entity → pojo` 重构后遗留的 MyBatis 类型别名包配置，使后端测试恢复可运行。

## 接口契约

### 请求

- 方法与路径：`POST /api/files`
- 认证：`Authorization: Bearer <token>`
- Content-Type：`multipart/form-data`，boundary 由客户端生成
- 参数：
  - `file`：必填，单个图片文件
  - `scene`：可选，默认 `work`
- `scene` 允许值：`work`、`practice`、`post`、`chat`、`assignment`、`avatar`

### 文件约束

- 最大文件大小：10MB
- 允许扩展名：`.jpg`、`.jpeg`、`.png`、`.webp`
- 允许 Content-Type：`image/jpeg`、`image/png`、`image/webp`
- 扩展名和 Content-Type 必须匹配：`.jpg/.jpeg → image/jpeg`、`.png → image/png`、`.webp → image/webp`
- 文件为空、扩展名缺失或不合法、Content-Type 不合法、scene 不合法时返回 `400`

### 成功响应

统一响应结构为 `{ code, message, data }`，成功时 `code=0`、`message="ok"`，`data` 包含：

- `url`：公共读稳定 URL
- `name`：原始文件名；原始名称为空时使用生成的对象名
- `size`：文件字节数
- `contentType`：经过校验的 MIME 类型

### 错误响应

- 参数或文件校验失败：HTTP 400，统一错误响应
- 未认证或 Token 无效：HTTP 401
- OSS 上传失败：HTTP 500，不在响应或日志中输出 AccessKey Secret
- 不使用本地磁盘回退；OSS 失败时接口必须失败，避免返回不可持久访问的 URL

## OSS 对象与 URL 设计

对象 Key 格式：

```text
{scene}/{yyyy}/{MM}/{dd}/{uuid}.{extension}
```

示例：

```text
practice/2026/07/16/550e8400-e29b-41d4-a716-446655440000.png
```

公共 URL 由配置项 `public-base-url` 与对象 Key 拼接。配置加载时规范化结尾斜杠，避免重复或缺失 `/`。

## 组件边界

### OssProperties

使用 Spring Boot Configuration Properties 承载 OSS 配置，只保存配置值，不实现上传逻辑。属性来自环境变量：

- `ALIYUN_OSS_ACCESS_KEY_ID`
- `ALIYUN_OSS_ACCESS_KEY_SECRET`
- `ALIYUN_OSS_REGION`
- `ALIYUN_OSS_ENDPOINT`
- `ALIYUN_OSS_BUCKET`
- `ALIYUN_OSS_PUBLIC_BASE_URL`

项目配置文件只包含环境变量占位符，不包含真实凭据。

本次已确认的非敏感 OSS 参数为：

- Region：`cn-shanghai`
- Endpoint：`oss-cn-shanghai.aliyuncs.com`
- Bucket：`2026summer`
- 默认公共地址：`https://2026summer.oss-cn-shanghai.aliyuncs.com/`

AccessKey ID 和 AccessKey Secret 使用用户昨天 demo 中已有的值，但只迁移到当前运行环境；不得复制为 Java 常量或提交到配置文件。

### OssClientConfig

使用阿里云 OSS V2 SDK 创建单例 `OSSClient`，凭据由 `StaticCredentialsProvider` 从 `OssProperties` 获取；应用关闭时释放 Client。

### ObjectStorageGateway

封装 OSS SDK 的 `putObject` 和测试清理所需的删除能力。业务 Service 依赖该接口，不直接依赖 SDK，便于单元测试模拟上传成功和失败。

### FileStorageService

负责：

- 校验 file、scene、扩展名、Content-Type 和大小；
- 生成日期分层 UUID 对象 Key；
- 调用 ObjectStorageGateway 上传；
- 构造稳定公共 URL 和响应 DTO；
- 将 SDK 异常转换为项目统一业务异常。

### FileController

只负责接收 multipart 请求、获取当前认证上下文并调用 Service，返回统一响应。Controller 不拼接 URL、不生成对象 Key、不直接调用 OSS SDK。

## 数据流

1. 客户端携带 JWT，向 `POST /api/files` 提交 `file` 和可选 `scene`。
2. Spring Security 校验 Token。
3. Controller 将 MultipartFile 和 scene 交给 FileStorageService。
4. Service 完成所有输入校验并生成对象 Key。
5. ObjectStorageGateway 将输入流上传到指定 Bucket。
6. Service 返回 `{url, name, size, contentType}`。
7. Controller 包装为统一成功响应。

## MyBatis 前置修复

当前 Java 模型已从 `com.onestroke.onestroke.entity` 移至 `com.onestroke.onestroke.pojo`，但 `application.yml` 仍扫描旧包，导致 `Checkin` 等类型别名无法解析。本次将：

```yaml
mybatis:
  type-aliases-package: com.onestroke.onestroke.pojo
```

该修复只对齐用户已进行的包迁移，不改动 Mapper SQL 或业务行为。

## 依赖与配置

- 采用昨天 demo 已验证的阿里云 OSS V2 Java SDK系列；用户补充的 V1 SDK 示例只作为 Region、Endpoint、Bucket 和凭据信息来源，不混用两套客户端 API。
- 实施阶段从 `F:\practice\demo` 读取现有 Region、Endpoint、Bucket 和凭据，但只注入当前进程或本机未跟踪环境，不复制到仓库文件。
- Spring multipart 限制配置为单文件 10MB、单请求 11MB；业务层仍执行独立的文件内容 10MB 校验。
- 如果 OSS 环境变量缺失，应用启动应给出明确配置错误，不回显凭据值。
- `application-test.yml` 使用无权限的虚拟 OSS 配置，并在测试中替换 ObjectStorageGateway；测试配置不包含真实凭据，也不会发起网络请求。

## 测试策略

### Service 单元测试

- 合法 JPG/PNG/WebP 上传成功；
- 空文件失败；
- 超过 10MB 失败；
- 扩展名不支持失败；
- Content-Type 不支持失败；
- 扩展名与 Content-Type 不匹配失败；
- scene 不支持失败；
- 对象 Key 符合 scene/date/UUID 结构；
- OSS Gateway 异常转换为统一 500 错误；
- URL 拼接不产生重复斜杠。

### Controller 测试

- 携带有效 JWT 的 multipart 请求返回统一成功结构；
- 缺少文件或非法参数返回 400；
- 未认证请求返回 401；
- 不手工要求 multipart Content-Type boundary。

### 回归与集成验证

- 修复 MyBatis 别名后运行完整 `mvn test`；
- 运行现有 Postman Collection 契约测试，确认文件上传请求仍与接口一致；
- 使用昨天 demo 的 OSS 配置上传一个最小测试图片，确认返回 URL 可通过 HTTP 访问；
- 冒烟测试结束后删除测试对象，避免 Bucket 残留测试文件；
- 检查 Git 差异，确认无真实 AccessKey、Secret 或本地配置被提交。

## 非目标

- 不实现前端直传或签名 URL；
- 不实现多文件上传；
- 不实现图片压缩、裁剪、缩略图或内容审核；
- 不实现本地磁盘存储回退；
- 不修改作品、练字、社区、聊天或作业的业务接口。
