# 一笔一划 Postman 接口测试集合设计

## 目标

根据 `docs/backend/一笔一划接口文档-V1.0.md` 生成可直接导入 Postman 的接口测试集合，同时覆盖当前已实现接口和文档中规划的待实现接口。集合应便于按业务模块独立导入、开发和回归测试。

## 输出范围

输出目录为 `docs/backend/postman/`，按接口文档业务模块生成以下 10 个 Postman Collection v2.1 文件：

1. `用户相关接口.postman_collection.json`
2. `首页统计与打卡接口.postman_collection.json`
3. `课程接口.postman_collection.json`
4. `练字记录接口.postman_collection.json`
5. `作品接口.postman_collection.json`
6. `交流社区接口.postman_collection.json`
7. `消息与聊天接口.postman_collection.json`
8. `作业与批改接口.postman_collection.json`
9. `周边商城接口.postman_collection.json`
10. `文件上传接口.postman_collection.json`

总计覆盖接口文档中的 43 个请求，其中 17 个为当前后端已实现请求，26 个为待实现请求。

## Collection 公共约定

- Collection schema 使用 `https://schema.getpostman.com/json/collection/v2.1.0/collection.json`。
- 所有中文名称和示例数据使用 UTF-8 编码。
- 所有 URL 使用 `{{baseUrl}}`，默认值为 `http://localhost:8080/api`。
- 每个集合保存独立的 `token` 变量，并提供测试账号、密码和该模块常用资源 ID 变量。
- 除注册、登录外，请求统一使用 Bearer Token：`{{token}}`。
- 用户认证集合中的登录和注册请求在业务成功时从 `data.token` 自动写入 Collection 变量 `token`。
- 若用户单独导入其他集合，可手工填写该集合的 `token` 变量。

## 请求组织与标识

- 每个文档接口对应一个 Postman 请求，不合并、不遗漏。
- 已实现请求保持文档中的中文名称。
- 待实现请求名称添加 `【待实现】`，说明中注明当前后端可能返回 404，接口开发完成后可直接复测。
- Query、Path、JSON Body 和 multipart/form-data 参数均按接口文档提供可编辑示例。
- 文件上传请求包含 `file` 类型占位字段；Postman 导入后由测试者选择本地文件。

## 自动变量流转

- 登录或注册成功后保存 `token`。
- 创建练字记录成功后保存返回的记录 ID，供更新请求使用。
- 创建作品成功后保存返回的作品 ID，供删除请求使用。
- 其他带 Path ID 的请求使用清晰的 Collection 变量，例如 `courseId`、`postId`、`conversationId`、`assignmentId`、`submissionId` 和 `productId`。
- 自动保存变量只在响应符合统一成功格式且目标字段存在时执行，避免脚本异常覆盖已有值。

## 测试断言

每个请求至少检查：

- HTTP 响应状态码属于合理范围；
- 响应 Content-Type 为 JSON；
- 响应体可以解析为 JSON；
- 响应包含 `code` 和 `message` 字段。

已实现接口在成功响应下进一步检查：

- `code === 0`；
- `message` 为字符串；
- `data` 的关键字段或数组/对象类型符合接口文档。

待实现接口保留最终成功契约断言。当前后端尚未实现时，404 或非成功响应会明确显示为测试失败，用于提示接口仍未交付；实现完成后无需修改 Collection 即可复测。

## 校验标准

- 10 个文件均可通过 JSON 解析。
- 每个文件均符合 Postman Collection v2.1 的必要顶层结构。
- 文件内请求数合计为 43，并与接口文档逐项对应。
- 请求方法、路径、认证方式和请求体与接口文档一致。
- 当前控制器中的 17 个映射全部被覆盖。
- 不修改现有后端源码，也不覆盖用户工作区中的未提交改动。
