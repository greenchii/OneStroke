# 消息、聊天与好友闭环设计

## 目标

在现有一笔一划前后端中完整实现消息与聊天板块，并补充“搜索用户、申请好友、接受后自动创建会话”的最小好友闭环。聊天采用 Spring WebSocket + STOMP 实时推送，所有写操作仍通过 REST 落库，确保消息可靠、权限明确且可以通过 Postman 独立验证。

## 范围

本次包含：

- 实现接口文档中消息与聊天板块的 6 个待实现 REST 接口。
- 新增 7 个好友闭环 REST 接口和 1 个会话已读接口。
- 给用户增加 `student/teacher` 身份。
- 将好友申请整合进现有消息通知页。
- 改造现有聊天页，使会话、历史消息、文本和图片消息均使用真实后端数据。
- 使用 STOMP 推送好友、通知、会话和聊天事件。
- 更新接口文档、Postman 生成器、10 个静态 Collection、校验器和实现状态。
- 提供当前 MySQL 的非破坏性升级脚本，并更新全新环境使用的 schema 与测试数据。

本次不包含：

- 群聊、撤回、删除消息、语音、视频通话。
- 在线状态、正在输入、消息送达状态等 presence 能力。
- 好友分组、黑名单、备注名、通讯录独立页面。
- 由 WebSocket 直接写数据库。

## 已确认决策

- 聊天使用 Spring WebSocket + STOMP，不使用轮询、原生 WebSocket 或 SSE。
- REST 负责业务写入，STOMP 只推送已成功提交的数据。
- 好友申请通过后自动创建唯一私聊会话，不提供绕过好友关系的公开创建会话接口。
- 用户增加 `role=student/teacher`。
- 好友申请入口整合进 `MessagesView.vue`，不新增独立通讯录页面。
- 图片消息先复用 `POST /api/files?scene=chat` 上传，再将返回 URL 写入聊天消息。
- Postman 继续保持 10 个 Collection；总 REST 请求数从 42 增加到 50。

## 总体架构

后端拆分为三个业务边界：

1. 好友模块负责用户搜索、好友申请、申请处理、好友查询和删除。
2. 通知模块负责通知分类、分页、未读计数及已读操作。
3. 聊天模块负责会话成员鉴权、会话列表、历史消息、发送消息和会话已读。

请求链路保持现有项目风格：

```text
JWT Filter
  -> Controller
  -> Service transaction
  -> MyBatis Mapper
  -> MySQL
  -> RealtimeEventPublisher
  -> STOMP user destination
  -> Vue realtime service
```

事件只在数据库事务成功后发布。前端断线重连后重新拉取 REST 数据，REST 是最终事实来源，WebSocket 事件用于降低页面刷新延迟。

## 核心业务流程

### 好友申请与会话创建

```text
用户 A 搜索用户 B
  -> A 发送好友申请
  -> 后端创建 friend_request 与 B 的 friend 通知
  -> B 通过 STOMP 实时收到申请
  -> B 在消息页点击接受
  -> 单事务更新申请状态、建立双向好友关系、创建唯一私聊会话
  -> 双方收到好友状态和会话创建事件
  -> 双方会话列表出现该会话
```

### 发送聊天消息

```text
前端提交文本或已上传的图片 URL
  -> REST 校验当前用户是会话成员且双方仍为好友
  -> 保存 chat_message 并更新 conversation.updated_at
  -> 事务提交后向双方推送 CHAT_MESSAGE_CREATED
  -> 当前会话追加消息；其他会话更新摘要、未读数并置顶
```

## 数据模型

### users 扩展

新增：

```text
role varchar(16) not null default 'student'
```

仅允许 `student` 和 `teacher`。已有用户迁移后默认为 `student`；注册请求允许显式传入身份。

### friend_requests

字段：

- `id`
- `requester_id`
- `recipient_id`
- `message`
- `status`：`pending/accepted/rejected`
- `created_at`
- `updated_at`

Service 禁止向自己申请、向已有好友申请或重复创建 pending 申请。接受和拒绝使用带当前状态条件的更新，防止重复处理。

### friendships

字段：

- `user_id`
- `friend_user_id`
- `created_at`

主键为 `(user_id, friend_user_id)`。接受申请时写入 A->B 和 B->A 两条记录，便于按当前用户直接查询好友。

### notifications

字段：

- `id`
- `user_id`
- `actor_user_id`
- `type`：`like/comment/follow/system/friend`
- `title`
- `read_flag`
- `target_type`
- `target_id`
- `created_at`

好友申请通知使用 `target_type=friend_request`、`target_id=friend_requests.id`。接口返回 `read` 字段而数据库使用 `read_flag`，避免保留字冲突。

### conversations

字段：

- `id`
- `type`：当前固定 `direct`
- `direct_pair_key`
- `created_at`
- `updated_at`

`direct_pair_key` 使用较小用户 ID 与较大用户 ID 组成稳定键，并建立唯一约束，确保同一对用户只能有一个私聊会话。

### conversation_members

字段：

- `conversation_id`
- `user_id`
- `last_read_message_id`
- `joined_at`

主键为 `(conversation_id, user_id)`。所有会话读取、发送和已读操作都以成员关系鉴权。

### chat_messages

字段：

- `id`
- `conversation_id`
- `sender_id`
- `client_message_id`
- `type`：`text/image`
- `content`
- `image`
- `sent_at`

文本消息必须有非空 `content`；图片消息必须有非空 `image`。`client_message_id` 可选；提供时与 `sender_id` 建立唯一约束，避免客户端网络重试产生重复消息。

## REST 接口

所有接口均需要 JWT，响应继续使用 `{code,message,data}`。

### 原消息与聊天接口

```text
GET  /api/notifications
PUT  /api/notifications/{id}/read
PUT  /api/notifications/read-all
GET  /api/chat/conversations
GET  /api/chat/conversations/{id}/messages
POST /api/chat/conversations/{id}/messages
```

通知列表参数：

- `type=all/like/comment/follow/system/friend`
- `pageNum` 默认 1
- `pageSize` 默认 10，限制最大值

通知响应保留 `unreadCount、categoryCounts、total、items`；通知项包含 `id、type、title、createdAt、read、targetType、targetId`。

会话消息查询支持 `beforeId` 和 `pageSize`。消息返回 `id、senderId、type、content、image、sentAt、mine`。

发送请求：

```json
{
  "clientMessageId": "9e080a21-9827-49a7-ac54-10dccd4c20ec",
  "type": "text",
  "content": "好的！明天见",
  "image": null
}
```

### 好友闭环接口

```text
GET    /api/users/search?keyword=&role=&pageNum=&pageSize=
POST   /api/friend-requests
GET    /api/friend-requests?type=received|sent&status=pending
PUT    /api/friend-requests/{id}/accept
PUT    /api/friend-requests/{id}/reject
GET    /api/friends
DELETE /api/friends/{friendUserId}
```

发送好友申请：

```json
{
  "targetUserId": 2,
  "message": "王老师您好，我想添加您为好友"
}
```

接受响应返回好友与自动创建或复用的会话信息。删除好友不删除历史消息和会话，但双方不能继续发送；重新成为好友后复用原会话。

### 会话已读接口

```text
PUT /api/chat/conversations/{id}/read
```

请求可携带当前已读到的 `lastMessageId`；未提供时标记到该会话最新消息。接口更新 `conversation_members.last_read_message_id` 并返回剩余未读数。

## WebSocket 与 STOMP

端点：

```text
/ws
```

客户端在 STOMP CONNECT Header 中发送：

```text
Authorization: Bearer <JWT>
```

握手和 CONNECT 阶段验证 JWT，用户身份只取服务端解析结果，不接受消息体中的用户 ID。

用户订阅：

```text
/user/queue/chat
/user/queue/notifications
/user/queue/friends
```

统一事件格式：

```json
{
  "eventId": "uuid",
  "type": "CHAT_MESSAGE_CREATED",
  "occurredAt": "2026-07-20T10:30:00+08:00",
  "data": {}
}
```

事件类型：

- `CHAT_MESSAGE_CREATED`
- `CONVERSATION_CREATED`
- `CONVERSATION_UPDATED`
- `FRIEND_REQUEST_CREATED`
- `FRIEND_REQUEST_ACCEPTED`
- `FRIEND_REQUEST_REJECTED`
- `NOTIFICATION_CREATED`
- `NOTIFICATION_READ`

WebSocket 仅推送业务事件，不承载消息持久化命令。断线期间的缺失事件通过重连后的 REST 刷新补偿。

## 后端组件

新增或扩展：

```text
FriendController / FriendService / FriendServiceImpl / FriendMapper
NotificationController / NotificationService / NotificationServiceImpl / NotificationMapper
ChatController / ChatService / ChatServiceImpl / ChatMapper
WebSocketConfig / WebSocketAuthInterceptor
RealtimeEventPublisher / StompRealtimeEventPublisher
好友、通知、会话、消息相关 POJO、DTO 和 VO
```

MyBatis XML 负责分页、计数、会话摘要和成员权限查询。Service 负责事务边界、业务状态与事件发布。Controller 不直接访问 Mapper。

## 前端设计

新增：

```text
frontend/src/api/friend.js
frontend/src/api/notification.js
frontend/src/api/chat.js
frontend/src/services/realtime.js
```

### MessagesView

- 从后端加载分类计数、分页通知和好友申请。
- 左侧增加好友申请分类与待处理数量。
- 普通通知支持单条已读和全部已读。
- 好友申请卡片支持接受和拒绝；接受成功后提供进入会话操作。
- 响应 STOMP 好友和通知事件，并通过 REST 刷新相关数据。
- 展示 loading、empty、error 和分页状态。

### ChatView

- 左侧加载真实会话列表、最后消息、时间和未读数。
- 路由使用 `/chat/:conversationId?`，保持 `/chat` 入口兼容。
- 选择会话后加载历史消息；向上滚动使用 `beforeId` 加载更早记录。
- 文本发送显示临时发送中状态，REST 成功后用正式消息替换。
- 图片先上传 `/api/files?scene=chat`，再发送图片消息。
- 当前会话收到实时消息时追加并标记已读；其他会话更新摘要、未读数并置顶。
- STOMP 断线自动重连，重连后重新获取会话和当前消息。
- 移除静态“在线”文案，改为真实身份、年级或学校信息。

### 注册与用户展示

- 注册页面增加学生/老师身份选择。
- 搜索、好友、会话和聊天顶部统一展示 `role` 的中文标签。
- 现有未传 role 的注册调用由后端默认设为 `student`，保持兼容。

## 错误处理与安全

- 向自己申请好友：400。
- 参数、消息类型或内容不合法：400。
- 用户、申请、通知、好友、会话或消息不存在：404。
- 重复 pending 申请或已经是好友：409。
- 非申请接收者处理申请、非会话成员访问或发送：403。
- 好友已删除后继续发送：403。
- WebSocket JWT 缺失、过期或非法：拒绝 STOMP CONNECT。
- 日志不输出 JWT、聊天图片凭据或 OSS AccessKey。
- 用户搜索不返回密码哈希、手机号等不必要字段。

## 数据库升级

`schema.sql` 更新为完整的新建结构，测试环境继续从该文件初始化。另提供只包含 `ALTER TABLE` 和 `CREATE TABLE IF NOT EXISTS` 的非破坏性升级脚本，供当前 MySQL 执行；升级脚本不得删除现有用户、课程、练字、作品、打卡或上传数据。

升级后提供至少两个不同身份的测试用户、好友申请、通知、好友关系、私聊会话和历史消息种子数据，支持前后端与 Postman 联调。

## Postman 与文档同步

- 接口文档消息与聊天板块改为已实现，并补充好友闭环、身份字段、会话已读和 STOMP 说明。
- `消息与聊天接口.postman_collection.json` 从 6 个请求增加到 14 个请求。
- 原 6 个请求移除 `【待实现】`，新增 8 个请求直接标记为已实现。
- 继续保持 10 个 Collection，总 REST 请求精确为 50。
- 更新 `generate_collections.py`、`validate_collections.py` 和 `test_collection_contracts.py` 的完整 manifest、实现映射、待实现数量及响应断言。
- Collection v2.1 负责 REST 契约；STOMP 连接与推送由集成测试和前端测试验证，不伪装成普通 HTTP 请求。
- 现有跨 Collection Token 作用域问题通过共享 Postman Environment 说明处理；生成物不得声称登录 Collection 的局部变量会自动传播到其他 Collection。

## 测试与验收

后端至少覆盖：

- 用户搜索和角色过滤。
- 自己、重复申请、已有好友等失败路径。
- 接受/拒绝权限和重复处理。
- 接受时双向好友关系与唯一会话的事务一致性。
- 通知分类、计数、分页、单条与全部已读。
- 会话成员鉴权、列表摘要、历史游标分页和未读数。
- 文本/图片消息验证、好友限制、`clientMessageId` 幂等。
- STOMP JWT 鉴权和三类用户队列推送。

前端至少覆盖：

- 14 个 REST API 的方法、路径、参数和请求体。
- 消息页分类、已读、好友接受/拒绝、实时刷新。
- 聊天页会话切换、历史加载、文本/图片发送和非当前会话未读数。
- STOMP 连接、断线重连、事件路由和 REST 补偿刷新。

全量验证：

```text
backend: mvn test
frontend: npm test
frontend: npm run build
postman: 10 collections, 50 requests, exact manifest validation
```

最终人工联调使用两个账号完成：

```text
搜索用户 -> 发送申请 -> 实时收到申请 -> 接受
-> 自动生成会话 -> 双向实时发送文本 -> 上传并发送图片
-> 已读与未读数正确 -> 刷新页面后历史仍存在
```

## 工作区与提交约束

当前工作区已有用户的 `entity -> pojo` 重构和本地配置改动。实施时必须保留这些改动，功能提交不得吞并、覆盖或重新格式化无关文件。数据库升级、后端、前端、Postman 和文档应按可审查范围分批提交。
