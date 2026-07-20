# 消息、聊天与好友闭环 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 实现用户身份、好友申请、通知、唯一私聊会话、REST 持久化和 STOMP 实时推送，并把现有消息/聊天页面改造成可由两个真实账号端到端使用的前后端功能。

**Architecture:** REST 是所有业务写入与补偿读取的唯一入口，MyBatis + MySQL 保存好友、通知、会话和消息；事务提交后通过 Spring WebSocket/STOMP 用户队列推送事件。Vue 页面通过 Axios 调用 14 个 REST 接口，通过 `@stomp/stompjs` 接收实时事件，断线重连后使用 REST 恢复最终状态。

**Tech Stack:** Java 21、Spring Boot 3.5.16、Spring Security、Spring WebSocket/STOMP、MyBatis 3.0.5、MySQL 8/H2、JUnit 5、MockMvc、Vue 3、Axios、Pinia、Element Plus、`@stomp/stompjs`、Vitest、Postman Collection v2.1。

## Global Constraints

- 保留当前工作区用户已有的 `entity -> pojo` 重构、已暂存 POJO 和本地配置；功能提交不得吸收、覆盖或重新格式化无关改动。
- 执行阶段先把当前 `entity -> pojo` 重构审计并单独固化为基线提交，再使用 `superpowers:using-git-worktrees` 创建隔离 worktree；本地 OSS 配置和无关文档仍保持未提交且不进入功能分支。
- 所有 `/api/**` 继续使用 JWT；WebSocket STOMP CONNECT 使用 `Authorization: Bearer <JWT>`。
- REST 写数据库，STOMP 只推送事务成功后的事件；不增加 `@MessageMapping` 写入入口。
- 用户角色仅允许 `student`、`teacher`，缺省为 `student`。
- 同一对用户只允许一个 direct 会话；非好友不得发送新消息；删除好友保留历史。
- 文本消息必须有 `content`，图片消息必须有 `image`；图片 URL 来自 `/api/files?scene=chat`。
- Postman 保持精确 10 个 Collection，总 REST 请求精确 50 个，Controller 映射精确 32 个，待实现标记精确 18 个。
- Maven 命令必须从 `backend/` 执行；前端命令必须从 `frontend/` 执行。
- 不提交数据库密码、JWT、OSS AccessKey、聊天 Token 或其他真实凭据。

---

## File Structure

### Backend database and identity

- Modify: `backend/src/main/resources/db/schema.sql` — 完整新建结构和外键删除顺序。
- Modify: `backend/src/main/resources/db/data.sql` — 多身份用户、好友、通知、会话和消息测试数据。
- Create: `backend/src/main/resources/db/migration/V2__messages_chat_friends.sql` — 当前 MySQL 非破坏性升级。
- Modify: `backend/src/main/java/com/onestroke/onestroke/pojo/User.java` — 增加 role。
- Modify: `backend/src/main/java/com/onestroke/onestroke/dto/RegisterRequest.java` — 注册身份校验。
- Modify: `backend/src/main/java/com/onestroke/onestroke/vo/UserVo.java` — 返回身份。
- Modify: `backend/src/main/java/com/onestroke/onestroke/mapper/UserMapper.java` — 搜索用户。
- Modify: `backend/src/main/resources/mapper/UserMapper.xml` — role 写入和搜索 SQL。
- Modify: `backend/src/main/java/com/onestroke/onestroke/service/impl/AuthServiceImpl.java` — role 默认值和 VO 映射。

### Backend realtime

- Modify: `backend/pom.xml` — `spring-boot-starter-websocket`。
- Create: `backend/src/main/java/com/onestroke/onestroke/config/WebSocketConfig.java` — `/ws`、用户队列和 broker。
- Create: `backend/src/main/java/com/onestroke/onestroke/security/WebSocketAuthInterceptor.java` — STOMP CONNECT JWT 鉴权。
- Create: `backend/src/main/java/com/onestroke/onestroke/realtime/RealtimeEvent.java` — 统一事件。
- Create: `backend/src/main/java/com/onestroke/onestroke/realtime/RealtimeEventPublisher.java` — 提交后推送接口。
- Create: `backend/src/main/java/com/onestroke/onestroke/realtime/StompRealtimeEventPublisher.java` — `SimpMessagingTemplate` 适配器。

### Backend friend, notification, and chat

- Create: `backend/src/main/java/com/onestroke/onestroke/pojo/FriendRequest.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/pojo/Friendship.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/pojo/Notification.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/pojo/Conversation.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/pojo/ConversationMember.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/pojo/ChatMessage.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/dto/FriendRequestCreateRequest.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/dto/ChatMessageRequest.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/dto/ConversationReadRequest.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/UserSearchPageVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/FriendRequestPageVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/FriendRequestVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/FriendVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/FriendAcceptVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/NotificationPageVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/NotificationVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/ConversationVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/ChatMessageVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/ConversationReadVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/mapper/FriendMapper.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/mapper/NotificationMapper.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/mapper/ChatMapper.java`
- Create: `backend/src/main/resources/mapper/FriendMapper.xml`
- Create: `backend/src/main/resources/mapper/NotificationMapper.xml`
- Create: `backend/src/main/resources/mapper/ChatMapper.xml`
- Create: `backend/src/main/java/com/onestroke/onestroke/service/FriendService.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/service/NotificationService.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/service/ChatService.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/service/impl/FriendServiceImpl.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/service/impl/NotificationServiceImpl.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/service/impl/ChatServiceImpl.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/controller/FriendController.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/controller/NotificationController.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/controller/ChatController.java`

### Frontend

- Modify: `frontend/package.json` and `frontend/package-lock.json` — STOMP dependency。
- Modify: `frontend/vite.config.js` — `/ws` WebSocket proxy。
- Create: `frontend/src/api/friend.js`
- Create: `frontend/src/api/notification.js`
- Create: `frontend/src/api/chat.js`
- Create: `frontend/src/api/file.js`
- Create: `frontend/src/services/realtime.js`
- Modify: `frontend/src/router/index.js` — `/chat/:conversationId?`。
- Modify: `frontend/src/views/auth/LoginView.vue` — 注册身份。
- Modify: `frontend/src/views/profile/MessagesView.vue` — 真实通知与好友申请。
- Modify: `frontend/src/views/profile/ChatView.vue` — 真实会话、历史、发送和实时事件。

### Tests, docs, and Postman

- Create: `backend/src/test/java/com/onestroke/onestroke/UserRoleIntegrationTests.java`
- Create: `backend/src/test/java/com/onestroke/onestroke/FriendIntegrationTests.java`
- Create: `backend/src/test/java/com/onestroke/onestroke/NotificationIntegrationTests.java`
- Create: `backend/src/test/java/com/onestroke/onestroke/ChatIntegrationTests.java`
- Create: `backend/src/test/java/com/onestroke/onestroke/WebSocketIntegrationTests.java`
- Modify: `frontend/src/api/modules.test.js`
- Create: `frontend/src/services/realtime.test.js`
- Create: `frontend/src/views/profile/MessagesView.test.js`
- Create: `frontend/src/views/profile/ChatView.test.js`
- Modify: `frontend/src/views/api-integration.test.js`
- Modify: `docs/backend/一笔一划接口文档-V1.0.md`
- Modify: `README.md`
- Modify: `scripts/postman/generate_collections.py`
- Modify: `scripts/postman/validate_collections.py`
- Modify: `scripts/postman/test_collection_contracts.py`
- Modify: `docs/backend/postman/消息与聊天接口.postman_collection.json`
- Create: `docs/backend/postman/OneStroke-Local.postman_environment.json`

---

### Task 0: 固化用户现有 entity -> pojo 重构基线

**Files:**
- Rename: `backend/src/main/java/com/onestroke/onestroke/entity/*.java` -> `backend/src/main/java/com/onestroke/onestroke/pojo/*.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/mapper/*.java` — import 指向 pojo。
- Modify: `backend/src/main/java/com/onestroke/onestroke/security/JwtAuthenticationFilter.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/security/UserPrincipal.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/service/impl/AuthServiceImpl.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/service/impl/CheckinServiceImpl.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/service/impl/CourseServiceImpl.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/service/impl/PracticeServiceImpl.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/service/impl/WorkServiceImpl.java`

**Interfaces:**
- Produces: 一个独立、可构建的 `com.onestroke.onestroke.pojo` 基线提交。
- Excludes: `application.yml` 中本地 OSS 配置、用户的后端目录说明改动和本功能设计/实现。

- [ ] **Step 1: 核对重构差异只改变包名和 import**

Run:

```powershell
git diff -- backend/src/main/java/com/onestroke/onestroke/entity backend/src/main/java/com/onestroke/onestroke/pojo backend/src/main/java/com/onestroke/onestroke/mapper backend/src/main/java/com/onestroke/onestroke/security backend/src/main/java/com/onestroke/onestroke/service/impl
git diff --cached --name-status
```

Expected: 8 个模型由 entity 移至 pojo，Mapper/Security/Service 只同步 import；没有消息功能、密钥或行为改动。

- [ ] **Step 2: 在当前基线上运行后端测试**

Run from `backend/`: `mvn test`

Expected: 现有完整测试 0 failures、0 errors；若失败，先按 `superpowers:systematic-debugging` 定位，不能把失败基线带入功能分支。

- [ ] **Step 3: 仅暂存重构文件**

逐个路径暂存：

```powershell
git add backend/src/main/java/com/onestroke/onestroke/entity
git add backend/src/main/java/com/onestroke/onestroke/pojo
git add backend/src/main/java/com/onestroke/onestroke/mapper
git add backend/src/main/java/com/onestroke/onestroke/security/JwtAuthenticationFilter.java
git add backend/src/main/java/com/onestroke/onestroke/security/UserPrincipal.java
git add backend/src/main/java/com/onestroke/onestroke/service/impl/AuthServiceImpl.java
git add backend/src/main/java/com/onestroke/onestroke/service/impl/CheckinServiceImpl.java
git add backend/src/main/java/com/onestroke/onestroke/service/impl/CourseServiceImpl.java
git add backend/src/main/java/com/onestroke/onestroke/service/impl/PracticeServiceImpl.java
git add backend/src/main/java/com/onestroke/onestroke/service/impl/WorkServiceImpl.java
```

`git diff --cached --name-only` 不得包含 `application.yml`、`docs/backend/后端目录结构说明.md` 或任何凭据文件。

- [ ] **Step 4: 提交重构基线**

```powershell
git commit -m "refactor: move backend models to pojo package"
```

Expected: 一个只包含现有重构的独立提交；用户本地配置和无关文档仍留在工作区。

- [ ] **Step 5: 创建功能 worktree**

在基线提交后使用 `superpowers:using-git-worktrees` 创建分支 `feat/realtime-messaging-chat`。把仍需保留但不得提交的本地配置以最小补丁同步到 worktree，并在开始 Task 1 前重新运行 `mvn test`。

---

### Task 1: 数据库结构、升级脚本与用户身份

**Files:**
- Modify: `backend/src/main/resources/db/schema.sql`
- Modify: `backend/src/main/resources/db/data.sql`
- Create: `backend/src/main/resources/db/migration/V2__messages_chat_friends.sql`
- Modify: `backend/src/main/java/com/onestroke/onestroke/pojo/User.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/dto/RegisterRequest.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/vo/UserVo.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/mapper/UserMapper.java`
- Modify: `backend/src/main/resources/mapper/UserMapper.xml`
- Modify: `backend/src/main/java/com/onestroke/onestroke/service/impl/AuthServiceImpl.java`
- Test: `backend/src/test/java/com/onestroke/onestroke/UserRoleIntegrationTests.java`

**Interfaces:**
- Produces: `RegisterRequest.role`、`User.role`、`UserVo.role`，值为 `student|teacher`。
- Produces: 好友、通知、会话和消息模块所需的 6 张新表。
- Produces: `UserMapper.search(Long,String,String,int,int)` 和 `UserMapper.countSearch(Long,String,String)`。

- [ ] **Step 1: 写角色集成失败测试**

新增 `UserRoleIntegrationTests`，用 MockMvc 注册老师并校验返回身份；再提交非法身份并校验 400：

```java
@Test
void registerPersistsTeacherRoleAndRejectsUnknownRole() throws Exception {
    mockMvc.perform(post("/api/auth/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {"account":"teacher-role","password":"123456","name":"王老师","role":"teacher"}
                    """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.data.user.role").value("teacher"));

    mockMvc.perform(post("/api/auth/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {"account":"bad-role","password":"123456","name":"非法用户","role":"admin"}
                    """))
        .andExpect(status().isBadRequest());
}
```

- [ ] **Step 2: 运行角色测试确认 RED**

Run: `mvn -Dtest=UserRoleIntegrationTests test`

Expected: FAIL，`$.data.user.role` 不存在或非法 role 未返回 400。

- [ ] **Step 3: 扩展角色模型与注册链路**

`RegisterRequest` 增加：

```java
@Pattern(regexp = "student|teacher")
private String role = "student";
```

`User`、`UserVo` 增加 `private String role;`。`AuthServiceImpl.register` 使用：

```java
user.setRole(StringUtils.hasText(request.getRole()) ? request.getRole() : "student");
```

`toVo` 设置 role；`UserMapper.xml` 的 insert 列和值都增加 role。

- [ ] **Step 4: 扩展完整 schema 和非破坏迁移**

`schema.sql` 在删除 users 前按以下顺序删除：

```sql
drop table if exists chat_messages;
drop table if exists conversation_members;
drop table if exists conversations;
drop table if exists notifications;
drop table if exists friendships;
drop table if exists friend_requests;
```

在 users 增加 `role varchar(16) not null default 'student'`，并创建规格中的 6 张表。关键约束必须包含：

```sql
constraint uk_conversations_direct_pair unique (direct_pair_key),
constraint uk_chat_messages_sender_client unique (sender_id, client_message_id),
primary key (user_id, friend_user_id),
primary key (conversation_id, user_id)
```

迁移文件使用以下 MySQL 8 可执行结构；每张表的列、索引和外键不得省略：

```sql
alter table users add column role varchar(16) not null default 'student' after avatar_text;

create table if not exists friend_requests (
    id bigint primary key auto_increment,
    requester_id bigint not null,
    recipient_id bigint not null,
    message varchar(255),
    status varchar(16) not null default 'pending',
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp,
    index idx_friend_requests_recipient_status (recipient_id, status),
    index idx_friend_requests_requester_status (requester_id, status),
    constraint fk_friend_requests_requester foreign key (requester_id) references users(id),
    constraint fk_friend_requests_recipient foreign key (recipient_id) references users(id)
);

create table if not exists friendships (
    user_id bigint not null,
    friend_user_id bigint not null,
    created_at timestamp not null default current_timestamp,
    primary key (user_id, friend_user_id),
    constraint fk_friendships_user foreign key (user_id) references users(id),
    constraint fk_friendships_friend foreign key (friend_user_id) references users(id)
);

create table if not exists notifications (
    id bigint primary key auto_increment,
    user_id bigint not null,
    actor_user_id bigint,
    type varchar(16) not null,
    title varchar(255) not null,
    read_flag boolean not null default false,
    target_type varchar(32),
    target_id bigint,
    created_at timestamp not null default current_timestamp,
    index idx_notifications_user_type_created (user_id, type, created_at),
    constraint fk_notifications_user foreign key (user_id) references users(id),
    constraint fk_notifications_actor foreign key (actor_user_id) references users(id)
);

create table if not exists conversations (
    id bigint primary key auto_increment,
    type varchar(16) not null default 'direct',
    direct_pair_key varchar(64) not null,
    created_at timestamp not null default current_timestamp,
    updated_at timestamp not null default current_timestamp on update current_timestamp,
    constraint uk_conversations_direct_pair unique (direct_pair_key)
);

create table if not exists conversation_members (
    conversation_id bigint not null,
    user_id bigint not null,
    last_read_message_id bigint,
    joined_at timestamp not null default current_timestamp,
    primary key (conversation_id, user_id),
    constraint fk_conversation_members_conversation foreign key (conversation_id) references conversations(id),
    constraint fk_conversation_members_user foreign key (user_id) references users(id)
);

create table if not exists chat_messages (
    id bigint primary key auto_increment,
    conversation_id bigint not null,
    sender_id bigint not null,
    client_message_id varchar(64),
    type varchar(16) not null,
    content varchar(2000),
    image varchar(1024),
    sent_at timestamp not null default current_timestamp,
    constraint uk_chat_messages_sender_client unique (sender_id, client_message_id),
    index idx_chat_messages_conversation_id (conversation_id, id),
    constraint fk_chat_messages_conversation foreign key (conversation_id) references conversations(id),
    constraint fk_chat_messages_sender foreign key (sender_id) references users(id)
);
```

迁移不得包含 `drop`、`truncate` 或删除已有业务数据的语句。

- [ ] **Step 5: 增加可联调种子数据**

`data.sql` 保留用户 1，并增加使用相同 BCrypt 测试密码的用户 2 和 3：

```sql
(2, 'teacher01', '$2a$10$9Dfkm6FZP/ddPqYoK.uVUOgX5IfM8cuF4f8eg54nPfY1OVrCfJDUW', '王老师', null, null, '一笔一划书法教研室', 'Lv.8 翰墨名师', 0, 0, 0, '王', 'teacher'),
(3, 'student02', '$2a$10$9Dfkm6FZP/ddPqYoK.uVUOgX5IfM8cuF4f8eg54nPfY1OVrCfJDUW', '李晨', null, '六年级', '北京市示例小学', 'Lv.4 墨香少年', 0, 0, 0, '晨', 'student')
```

复用文件中用户 1 的完整 BCrypt 哈希，不新增明文密码列。增加用户 1 与 3 的好友、会话和历史消息，以及一条用户 2 收到的 pending 好友申请。

- [ ] **Step 6: 添加用户搜索 Mapper 签名**

```java
List<User> search(@Param("currentUserId") Long currentUserId,
                  @Param("keyword") String keyword,
                  @Param("role") String role,
                  @Param("offset") int offset,
                  @Param("limit") int limit);

long countSearch(@Param("currentUserId") Long currentUserId,
                 @Param("keyword") String keyword,
                 @Param("role") String role);
```

SQL 必须排除当前用户，只返回 `id,name,role,grade,school,avatar_text` 所需字段。

- [ ] **Step 7: 运行测试和 schema 安全检查**

Run:

```powershell
mvn -Dtest=UserRoleIntegrationTests test
Select-String -Path src/main/resources/db/migration/V2__messages_chat_friends.sql -Pattern 'drop|truncate' -CaseSensitive:$false
```

Expected: 角色测试 PASS；迁移安全扫描无输出。

- [ ] **Step 8: 提交**

```powershell
git add backend/src/main/resources/db backend/src/main/java/com/onestroke/onestroke/pojo/User.java backend/src/main/java/com/onestroke/onestroke/dto/RegisterRequest.java backend/src/main/java/com/onestroke/onestroke/vo/UserVo.java backend/src/main/java/com/onestroke/onestroke/mapper/UserMapper.java backend/src/main/resources/mapper/UserMapper.xml backend/src/main/java/com/onestroke/onestroke/service/impl/AuthServiceImpl.java backend/src/test/java/com/onestroke/onestroke/UserRoleIntegrationTests.java
git commit -m "feat: add user roles and messaging schema"
```

### Task 2: STOMP 鉴权与事务后实时事件基础设施

**Files:**
- Modify: `backend/pom.xml`
- Create: `backend/src/main/java/com/onestroke/onestroke/config/WebSocketConfig.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/security/WebSocketAuthInterceptor.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/realtime/RealtimeEvent.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/realtime/RealtimeEventPublisher.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/realtime/StompRealtimeEventPublisher.java`
- Test: `backend/src/test/java/com/onestroke/onestroke/WebSocketIntegrationTests.java`

**Interfaces:**
- Produces: `void publishAfterCommit(Collection<Long> userIds, String queue, RealtimeEvent event)`。
- Produces: STOMP `/ws`，用户队列 `/user/queue/chat|notifications|friends`。

- [ ] **Step 1: 加入 WebSocket 依赖并写失败测试**

POM 增加：

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-websocket</artifactId>
</dependency>
```

测试构造合法/非法 CONNECT Message，调用 interceptor：

```java
Message<?> authenticated = interceptor.preSend(connectMessage("Bearer " + token), channel);
assertThat(SimpMessageHeaderAccessor.wrap(authenticated).getUser().getName())
        .isEqualTo(userId.toString());
assertThatThrownBy(() -> interceptor.preSend(connectMessage("Bearer invalid"), channel))
        .isInstanceOf(AccessDeniedException.class);
```

- [ ] **Step 2: 运行测试确认 RED**

Run: `mvn -Dtest=WebSocketIntegrationTests test`

Expected: FAIL，WebSocket 配置和 interceptor 尚不存在。

- [ ] **Step 3: 实现 CONNECT 鉴权**

`WebSocketAuthInterceptor.preSend` 只在 `StompCommand.CONNECT` 时读取首个 Authorization Header，要求 `Bearer ` 前缀，通过 `JwtService.parseUserId` 获取 ID，并设置：

```java
accessor.setUser(new UsernamePasswordAuthenticationToken(
        userId.toString(), null, List.of()));
```

缺失、过期和解析失败统一抛 `AccessDeniedException("Invalid WebSocket token")`，不得记录 Token。

- [ ] **Step 4: 实现 broker 配置**

```java
@EnableWebSocketMessageBroker
@Configuration
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    private final WebSocketAuthInterceptor authInterceptor;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOrigins("http://localhost:5173", "http://127.0.0.1:5173");
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/queue");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(authInterceptor);
    }
}
```

- [ ] **Step 5: 实现事务后 Publisher**

```java
public record RealtimeEvent(UUID eventId, String type, OffsetDateTime occurredAt, Object data) {
    public static RealtimeEvent of(String type, Object data) {
        return new RealtimeEvent(UUID.randomUUID(), type, OffsetDateTime.now(), data);
    }
}

public interface RealtimeEventPublisher {
    void publishAfterCommit(Collection<Long> userIds, String queue, RealtimeEvent event);
}
```

`StompRealtimeEventPublisher` 在事务活跃时注册 `TransactionSynchronization.afterCommit`；无事务时立即调用：

```java
messagingTemplate.convertAndSendToUser(
        userId.toString(), "/queue/" + queue, event);
```

- [ ] **Step 6: 测试提交前不推送、提交后推送**

使用 mock `SimpMessagingTemplate` 和 `TransactionTemplate`；事务回调完成前 verify no interactions，完成后校验目标用户、queue 和 event。

Run: `mvn -Dtest=WebSocketIntegrationTests test`

Expected: PASS，合法/非法 CONNECT 和提交后发布全部通过。

- [ ] **Step 7: 提交**

```powershell
git add backend/pom.xml backend/src/main/java/com/onestroke/onestroke/config/WebSocketConfig.java backend/src/main/java/com/onestroke/onestroke/security/WebSocketAuthInterceptor.java backend/src/main/java/com/onestroke/onestroke/realtime backend/src/test/java/com/onestroke/onestroke/WebSocketIntegrationTests.java
git commit -m "feat: add authenticated STOMP realtime events"
```

### Task 3: 好友搜索、申请、处理与自动创建会话

**Files:**
- Create: `backend/src/main/java/com/onestroke/onestroke/pojo/FriendRequest.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/pojo/Friendship.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/pojo/Conversation.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/pojo/ConversationMember.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/dto/FriendRequestCreateRequest.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/UserSearchPageVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/FriendRequestPageVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/FriendRequestVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/FriendVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/FriendAcceptVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/mapper/FriendMapper.java`
- Create: `backend/src/main/resources/mapper/FriendMapper.xml`
- Create: `backend/src/main/java/com/onestroke/onestroke/mapper/ChatMapper.java`
- Create: `backend/src/main/resources/mapper/ChatMapper.xml`
- Create: `backend/src/main/java/com/onestroke/onestroke/service/FriendService.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/service/ChatService.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/service/impl/FriendServiceImpl.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/service/impl/ChatServiceImpl.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/controller/FriendController.java`
- Test: `backend/src/test/java/com/onestroke/onestroke/FriendIntegrationTests.java`

**Interfaces:**
- Produces: 7 好友 REST 接口。
- Produces: `Long ChatService.ensureDirectConversation(Long userA, Long userB)`。
- Produces: `boolean FriendMapper.areFriends(Long userId, Long friendUserId)` 供聊天发送鉴权。

- [ ] **Step 1: 写好友闭环失败测试**

测试注册 student/teacher 两个账号，然后覆盖：

```java
GET  /api/users/search?keyword=王&role=teacher
POST /api/friend-requests
GET  /api/friend-requests?type=received&status=pending
PUT  /api/friend-requests/{id}/accept
GET  /api/friends
DELETE /api/friends/{friendUserId}
```

接受响应必须断言：

```java
.andExpect(jsonPath("$.data.status").value("accepted"))
.andExpect(jsonPath("$.data.friend.id").value(requesterId))
.andExpect(jsonPath("$.data.conversationId").isNumber());
```

再断言自己申请 400、重复 pending 409、非接收者 accept 403、第二次 accept 409、重复接受不创建第二会话。

- [ ] **Step 2: 运行测试确认 RED**

Run: `mvn -Dtest=FriendIntegrationTests test`

Expected: FAIL，`/api/users/search` 或 `/api/friend-requests` 返回 404。

- [ ] **Step 3: 定义 Mapper 接口**

`FriendMapper` 精确提供：

```java
boolean areFriends(Long userId, Long friendUserId);
FriendRequest findRequestById(Long id);
FriendRequest findPendingBetween(Long userA, Long userB);
int insertRequest(FriendRequest request);
int transitionRequest(Long id, Long recipientId, String fromStatus, String toStatus);
void insertFriendship(Long userId, Long friendUserId);
void deleteFriendship(Long userId, Long friendUserId);
List<FriendVo> listFriends(Long userId);
List<FriendRequestVo> listRequests(Long userId, String type, String status, int offset, int limit);
long countRequests(Long userId, String type, String status);
```

`ChatMapper` 先提供：

```java
Long findDirectConversationId(String directPairKey);
void insertConversation(Conversation conversation);
void insertMember(Long conversationId, Long userId);
long countDirectConversations(String directPairKey);
```

- [ ] **Step 4: 实现好友 Service 事务**

`accept` 必须按顺序执行：条件状态更新 -> 双向 friendship -> `ensureDirectConversation` -> 发布 `FRIEND_REQUEST_ACCEPTED` 和 `CONVERSATION_CREATED`。稳定 pair key：

```java
private String directPairKey(Long a, Long b) {
    return Math.min(a, b) + ":" + Math.max(a, b);
}
```

若 `transitionRequest` 返回 0，重新读取资源并返回 403/404/409 中的准确错误，不继续写好友关系。

- [ ] **Step 5: 实现 Controller**

Controller 所有 current user ID 只调用 `SecurityUtils.currentUserId()`。创建请求 DTO：

```java
public class FriendRequestCreateRequest {
    @NotNull private Long targetUserId;
    @Size(max = 255) private String message;
}
```

接受/拒绝无请求体；删除返回 `{removed:true,friendUserId}`。

- [ ] **Step 6: 运行好友测试**

Run: `mvn -Dtest=FriendIntegrationTests test`

Expected: 全部 PASS；接受后双方好友列表包含对方且 direct 会话计数为 1。

- [ ] **Step 7: 提交**

```powershell
git add backend/src/main/java/com/onestroke/onestroke/pojo/FriendRequest.java backend/src/main/java/com/onestroke/onestroke/pojo/Friendship.java backend/src/main/java/com/onestroke/onestroke/pojo/Conversation.java backend/src/main/java/com/onestroke/onestroke/pojo/ConversationMember.java backend/src/main/java/com/onestroke/onestroke/dto/FriendRequestCreateRequest.java backend/src/main/java/com/onestroke/onestroke/vo/UserSearchPageVo.java backend/src/main/java/com/onestroke/onestroke/vo/FriendRequestPageVo.java backend/src/main/java/com/onestroke/onestroke/vo/FriendRequestVo.java backend/src/main/java/com/onestroke/onestroke/vo/FriendVo.java backend/src/main/java/com/onestroke/onestroke/vo/FriendAcceptVo.java backend/src/main/java/com/onestroke/onestroke/mapper/FriendMapper.java backend/src/main/java/com/onestroke/onestroke/mapper/ChatMapper.java backend/src/main/resources/mapper/FriendMapper.xml backend/src/main/resources/mapper/ChatMapper.xml backend/src/main/java/com/onestroke/onestroke/service/FriendService.java backend/src/main/java/com/onestroke/onestroke/service/ChatService.java backend/src/main/java/com/onestroke/onestroke/service/impl/FriendServiceImpl.java backend/src/main/java/com/onestroke/onestroke/service/impl/ChatServiceImpl.java backend/src/main/java/com/onestroke/onestroke/controller/FriendController.java backend/src/test/java/com/onestroke/onestroke/FriendIntegrationTests.java
git commit -m "feat: add friend requests and automatic conversations"
```

提交前用 `git diff --cached --name-only` 确认 Task 0 已经固化且本任务只包含上方列出的好友与会话初始化文件；不得用宽泛 POJO 目录暂存命令，必须逐个 add 四个模型文件。

### Task 4: 通知查询和已读操作

**Files:**
- Create: `backend/src/main/java/com/onestroke/onestroke/pojo/Notification.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/NotificationPageVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/NotificationVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/mapper/NotificationMapper.java`
- Create: `backend/src/main/resources/mapper/NotificationMapper.xml`
- Create: `backend/src/main/java/com/onestroke/onestroke/service/NotificationService.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/service/impl/NotificationServiceImpl.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/controller/NotificationController.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/service/impl/FriendServiceImpl.java`
- Test: `backend/src/test/java/com/onestroke/onestroke/NotificationIntegrationTests.java`

**Interfaces:**
- Produces: 3 原通知 REST 接口。
- Produces: `NotificationVo create(Long userId, Long actorUserId, String type, String title, String targetType, Long targetId)`。

- [ ] **Step 1: 写通知失败测试**

覆盖 `type=all`、`type=friend`、分页、单条已读、全部已读、越权标记。响应断言：

```java
.andExpect(jsonPath("$.data.unreadCount").isNumber())
.andExpect(jsonPath("$.data.categoryCounts.friend").isNumber())
.andExpect(jsonPath("$.data.total").isNumber())
.andExpect(jsonPath("$.data.items[0].read").isBoolean());
```

- [ ] **Step 2: 运行测试确认 RED**

Run: `mvn -Dtest=NotificationIntegrationTests test`

Expected: FAIL，`/api/notifications` 返回 404。

- [ ] **Step 3: 实现 Mapper 与分页 VO**

`NotificationPageVo` 字段固定为：

```java
long unreadCount;
Map<String, Long> categoryCounts;
long total;
List<NotificationVo> items;
```

Mapper 的 update 必须带 `user_id`：

```sql
update notifications set read_flag = true
where id = #{id} and user_id = #{userId} and read_flag = false
```

全部已读返回实际 updated 行数。分类计数必须返回 all/like/comment/follow/system/friend 六个键，即使值为 0。

- [ ] **Step 4: 好友申请生成 friend 通知**

`FriendServiceImpl.createRequest` 调用：

```java
notificationService.create(
    targetUserId, currentUserId, "friend",
    requesterName + " 请求添加你为好友", "friend_request", request.getId());
```

NotificationService 在提交后向接收人 `/queue/notifications` 推送 `NOTIFICATION_CREATED`。

- [ ] **Step 5: 运行通知与好友回归**

Run: `mvn -Dtest=NotificationIntegrationTests,FriendIntegrationTests test`

Expected: PASS，好友申请创建通知，越权标记返回 404 或 403，不能更新他人通知。

- [ ] **Step 6: 提交**

```powershell
git add backend/src/main/java/com/onestroke/onestroke/pojo/Notification.java backend/src/main/java/com/onestroke/onestroke/vo/NotificationPageVo.java backend/src/main/java/com/onestroke/onestroke/vo/NotificationVo.java backend/src/main/java/com/onestroke/onestroke/mapper/NotificationMapper.java backend/src/main/resources/mapper/NotificationMapper.xml backend/src/main/java/com/onestroke/onestroke/service/NotificationService.java backend/src/main/java/com/onestroke/onestroke/service/impl/NotificationServiceImpl.java backend/src/main/java/com/onestroke/onestroke/controller/NotificationController.java backend/src/main/java/com/onestroke/onestroke/service/impl/FriendServiceImpl.java backend/src/test/java/com/onestroke/onestroke/NotificationIntegrationTests.java
git commit -m "feat: add realtime notifications"
```

### Task 5: 会话列表、历史消息、发送和已读

**Files:**
- Modify: `backend/src/main/java/com/onestroke/onestroke/pojo/Conversation.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/pojo/ConversationMember.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/pojo/ChatMessage.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/dto/ChatMessageRequest.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/dto/ConversationReadRequest.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/ConversationVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/ChatMessageVo.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/vo/ConversationReadVo.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/mapper/ChatMapper.java`
- Modify: `backend/src/main/resources/mapper/ChatMapper.xml`
- Modify: `backend/src/main/java/com/onestroke/onestroke/service/ChatService.java`
- Modify: `backend/src/main/java/com/onestroke/onestroke/service/impl/ChatServiceImpl.java`
- Create: `backend/src/main/java/com/onestroke/onestroke/controller/ChatController.java`
- Test: `backend/src/test/java/com/onestroke/onestroke/ChatIntegrationTests.java`

**Interfaces:**
- Produces: 4 chat REST 接口（会话、历史、发送、已读）。
- Consumes: `FriendMapper.areFriends`、`RealtimeEventPublisher`。

- [ ] **Step 1: 写聊天失败测试**

使用好友用户和陌生用户覆盖：会话列表、成员历史、beforeId 游标、文本发送、图片发送、clientMessageId 幂等、陌生人发送 403、非成员读取 403、已读后 unreadCount 为 0。

幂等断言：相同用户、相同 `clientMessageId` 的第二次 POST 返回同一 message id，数据库只有一行。

- [ ] **Step 2: 运行测试确认 RED**

Run: `mvn -Dtest=ChatIntegrationTests test`

Expected: FAIL，ChatController 不存在或 Mapper 方法缺失。

- [ ] **Step 3: 定义请求 DTO 验证**

```java
@Data
public class ChatMessageRequest {
    @Size(max = 64) private String clientMessageId;
    @NotBlank @Pattern(regexp = "text|image") private String type;
    @Size(max = 2000) private String content;
    @Size(max = 1024) private String image;
}

@Data
public class ConversationReadRequest {
    private Long lastMessageId;
}
```

Service 额外执行跨字段校验：text/content、image/image。

- [ ] **Step 4: 实现 ChatMapper 查询**

Mapper 必须提供：

```java
boolean isMember(Long conversationId, Long userId);
List<ConversationVo> listConversations(Long userId);
List<ChatMessage> listMessages(Long conversationId, Long beforeId, int limit);
ChatMessage findMessageByClientId(Long senderId, String clientMessageId);
void insertMessage(ChatMessage message);
void touchConversation(Long conversationId);
Long findLatestMessageId(Long conversationId);
void updateLastRead(Long conversationId, Long userId, Long lastMessageId);
long countUnread(Long conversationId, Long userId);
List<Long> listMemberIds(Long conversationId);
```

历史 SQL 使用 `id < beforeId`、`order by id desc limit`，Service 反转为时间升序返回。

- [ ] **Step 5: 实现 Service 权限与推送**

发送顺序：成员校验 -> 好友校验 -> 消息字段校验 -> clientMessageId 查重 -> insert -> touch -> 组装 VO -> 向双方 `/queue/chat` 发布 `CHAT_MESSAGE_CREATED` 和 `CONVERSATION_UPDATED`。

`mine` 必须按请求当前用户计算，不持久化。发送者自己的 unread 不增加；会话列表按 `updated_at desc`。

- [ ] **Step 6: 实现 Controller**

```java
@GetMapping("/conversations")
@GetMapping("/conversations/{id}/messages")
@PostMapping("/conversations/{id}/messages")
@PutMapping("/conversations/{id}/read")
```

历史 `pageSize` 默认 20，最大 100。已读请求体允许省略；Controller 用 `@RequestBody(required=false)`。

- [ ] **Step 7: 运行聊天、好友和 WebSocket 回归**

Run: `mvn -Dtest=ChatIntegrationTests,FriendIntegrationTests,WebSocketIntegrationTests test`

Expected: PASS，所有发送和权限场景通过。

- [ ] **Step 8: 提交**

```powershell
git add backend/src/main/java/com/onestroke/onestroke/pojo/Conversation.java backend/src/main/java/com/onestroke/onestroke/pojo/ConversationMember.java backend/src/main/java/com/onestroke/onestroke/pojo/ChatMessage.java backend/src/main/java/com/onestroke/onestroke/dto/ChatMessageRequest.java backend/src/main/java/com/onestroke/onestroke/dto/ConversationReadRequest.java backend/src/main/java/com/onestroke/onestroke/vo/ConversationVo.java backend/src/main/java/com/onestroke/onestroke/vo/ChatMessageVo.java backend/src/main/java/com/onestroke/onestroke/vo/ConversationReadVo.java backend/src/main/java/com/onestroke/onestroke/mapper/ChatMapper.java backend/src/main/resources/mapper/ChatMapper.xml backend/src/main/java/com/onestroke/onestroke/service/ChatService.java backend/src/main/java/com/onestroke/onestroke/service/impl/ChatServiceImpl.java backend/src/main/java/com/onestroke/onestroke/controller/ChatController.java backend/src/test/java/com/onestroke/onestroke/ChatIntegrationTests.java
git commit -m "feat: add persistent realtime chat APIs"
```

### Task 6: 前端 REST API 与 STOMP 客户端

**Files:**
- Modify: `frontend/package.json`
- Modify: `frontend/package-lock.json`
- Modify: `frontend/vite.config.js`
- Create: `frontend/src/api/friend.js`
- Create: `frontend/src/api/notification.js`
- Create: `frontend/src/api/chat.js`
- Create: `frontend/src/api/file.js`
- Create: `frontend/src/services/realtime.js`
- Modify: `frontend/src/api/modules.test.js`
- Create: `frontend/src/services/realtime.test.js`

**Interfaces:**
- Produces: 14 个 REST wrapper 和 `connectRealtime({token,onEvent,onState})`。

- [ ] **Step 1: 安装 STOMP 客户端**

Run: `npm install @stomp/stompjs`

Expected: package.json 和 package-lock.json 新增 `@stomp/stompjs`。

- [ ] **Step 2: 写 API 映射失败测试**

在 `modules.test.js` 逐一断言方法和路径，例如：

```javascript
await searchUsers({ keyword: '王', role: 'teacher', pageNum: 1, pageSize: 10 })
expect(capturedConfig).toMatchObject({ method: 'get', url: '/users/search' })

await acceptFriendRequest(7)
expect(capturedConfig).toMatchObject({ method: 'put', url: '/friend-requests/7/accept' })

await sendChatMessage(3, { type: 'text', content: '你好' })
expect(capturedConfig).toMatchObject({ method: 'post', url: '/chat/conversations/3/messages' })
```

覆盖 14 个请求，包含 query、body 和可选 read body。

- [ ] **Step 3: 运行 API 测试确认 RED**

Run: `npm test -- --run src/api/modules.test.js`

Expected: FAIL，friend/notification/chat/file 模块不存在。

- [ ] **Step 4: 实现 API wrappers**

`chat.js` 精确导出：

```javascript
export const listConversations = () => http.get('/chat/conversations')
export const listMessages = (id, params) => http.get(`/chat/conversations/${id}/messages`, { params })
export const sendChatMessage = (id, payload) => http.post(`/chat/conversations/${id}/messages`, payload)
export const markConversationRead = (id, payload = {}) => http.put(`/chat/conversations/${id}/read`, payload)
```

`file.js` 使用 FormData，禁止手工设置 multipart Content-Type：

```javascript
export function uploadChatImage(file) {
  const body = new FormData()
  body.append('file', file)
  body.append('scene', 'chat')
  return http.post('/files', body)
}
```

- [ ] **Step 5: 写 realtime 失败测试**

mock `Client`，断言：brokerURL 使用当前 host 的 `/ws`；connectHeaders 包含 Bearer；激活后订阅三个 queue；关闭调用 deactivate；onWebSocketClose 进入 reconnecting 状态。

- [ ] **Step 6: 实现 realtime service 和 Vite proxy**

```javascript
export function connectRealtime({ token, onEvent, onState = () => {} }) {
  const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  const client = new Client({
    brokerURL: `${protocol}//${window.location.host}/ws`,
    connectHeaders: { Authorization: `Bearer ${token}` },
    reconnectDelay: 3000,
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
  })
  client.onConnect = () => {
    onState('connected')
    for (const queue of ['chat', 'notifications', 'friends']) {
      client.subscribe(`/user/queue/${queue}`, frame => onEvent(JSON.parse(frame.body)))
    }
  }
  client.onWebSocketClose = () => onState('reconnecting')
  client.activate()
  return () => client.deactivate()
}
```

Vite 增加：

```javascript
'/ws': { target: 'ws://127.0.0.1:8080', ws: true },
```

- [ ] **Step 7: 运行 API 与 realtime 测试**

Run: `npm test -- --run src/api/modules.test.js src/services/realtime.test.js`

Expected: PASS。

- [ ] **Step 8: 提交**

```powershell
git add frontend/package.json frontend/package-lock.json frontend/vite.config.js frontend/src/api frontend/src/services frontend/src/api/modules.test.js
git commit -m "feat: add messaging APIs and STOMP client"
```

### Task 7: 消息通知页与好友申请交互

**Files:**
- Modify: `frontend/src/views/profile/MessagesView.vue`
- Create: `frontend/src/views/profile/MessagesView.test.js`
- Modify: `frontend/src/views/api-integration.test.js`

**Interfaces:**
- Consumes: notification/friend API、`connectRealtime`。
- Produces: 可分页通知、已读和好友申请 UI。

- [ ] **Step 1: 写页面失败测试**

mock API 后 mount，断言：

```javascript
expect(listNotifications).toHaveBeenCalledWith({ type: 'all', pageNum: 1, pageSize: 10 })
await wrapper.get('[data-test="category-friend"]').trigger('click')
expect(listFriendRequests).toHaveBeenCalledWith({ type: 'received', status: 'pending', pageNum: 1, pageSize: 10 })
await wrapper.get('[data-test="friend-accept-7"]').trigger('click')
expect(acceptFriendRequest).toHaveBeenCalledWith(7)
```

再覆盖单条已读、全部已读、loading、empty、error 和 `FRIEND_REQUEST_CREATED` 触发刷新。

- [ ] **Step 2: 运行页面测试确认 RED**

Run: `npm test -- --run src/views/profile/MessagesView.test.js`

Expected: FAIL，页面仍使用静态数组。

- [ ] **Step 3: 改造 MessagesView state 与交互**

使用 `ref` 保存 `activeType,pageNum,total,items,categoryCounts,unreadCount,friendRequests,loading,error`。页面 mounted 时加载 REST 并连接 realtime；unmounted 时调用 disconnect。

事件规则：

```javascript
if (['NOTIFICATION_CREATED', 'NOTIFICATION_READ'].includes(event.type)) loadNotifications()
if (event.type.startsWith('FRIEND_REQUEST_')) loadFriendRequests()
```

接受成功读取 `conversationId`，显示 `router.push(`/chat/${conversationId}`)` 的“去聊天”按钮。

- [ ] **Step 4: 保留现有视觉并加入状态样式**

保留双栏结构、分类图标和卡片视觉；增加 `data-test`、disabled、loading、empty、error、分页按钮以及好友操作按钮。不得继续使用硬编码消息数组或静态未读数。

- [ ] **Step 5: 运行消息页和 API integration 测试**

Run: `npm test -- --run src/views/profile/MessagesView.test.js src/views/api-integration.test.js`

Expected: PASS；`api-integration.test.js` 将 MessagesView 列入 backend-supported views 并禁止新增 mock import。

- [ ] **Step 6: 提交**

```powershell
git add frontend/src/views/profile/MessagesView.vue frontend/src/views/profile/MessagesView.test.js frontend/src/views/api-integration.test.js
git commit -m "feat: connect notifications and friend requests"
```

### Task 8: 实时聊天页、图片发送与注册身份

**Files:**
- Modify: `frontend/src/router/index.js`
- Modify: `frontend/src/views/profile/ChatView.vue`
- Create: `frontend/src/views/profile/ChatView.test.js`
- Modify: `frontend/src/views/auth/LoginView.vue`
- Modify: `frontend/src/views/api-integration.test.js`

**Interfaces:**
- Consumes: chat/file API、`connectRealtime`。
- Produces: `/chat/:conversationId?` 真实聊天页和角色注册 UI。

- [ ] **Step 1: 写聊天页失败测试**

覆盖：首次会话列表、route 参数选择会话、历史加载、文本发送、图片上传后发送、当前会话实时追加、其他会话未读并置顶、重连后刷新、已读调用。

文本发送断言：

```javascript
await wrapper.get('[data-test="chat-input"]').setValue('好的！明天见')
await wrapper.get('[data-test="chat-send"]').trigger('click')
expect(sendChatMessage).toHaveBeenCalledWith(1, expect.objectContaining({
  clientMessageId: expect.any(String), type: 'text', content: '好的！明天见', image: null,
}))
```

- [ ] **Step 2: 写注册身份失败测试**

切换注册模式、选择 teacher、提交，断言 auth.register payload 包含 `role:'teacher'`。登录模式 payload 不包含 role。

- [ ] **Step 3: 运行测试确认 RED**

Run: `npm test -- --run src/views/profile/ChatView.test.js src/views/auth/LoginView.test.js`

Expected: FAIL，聊天仍为静态页面且 role 控件不存在。若 LoginView 没有独立测试文件，创建 `frontend/src/views/auth/LoginView.test.js`。

- [ ] **Step 4: 实现路由和聊天 state**

路由改为：

```javascript
{ path: 'chat/:conversationId?', name: 'chat', component: () => import('../views/profile/ChatView.vue') }
```

ChatView 使用 `conversations,activeId,messages,beforeId,hasMore,draft,loading,error,realtimeState`。选择会话时 push route、拉历史并 mark read。

- [ ] **Step 5: 实现发送和实时合并**

临时消息以 `clientMessageId` 为键；REST 成功或 STOMP 收到相同 clientMessageId 时替换而不是追加。图片 input 使用 `accept="image/jpeg,image/png,image/webp"`，先 `uploadChatImage(file)` 再发送：

```javascript
await sendChatMessage(activeId.value, {
  clientMessageId: crypto.randomUUID(), type: 'image', content: null, image: uploaded.url,
})
```

其他会话事件更新 `lastMessage,lastMessageAt,unreadCount` 并移到数组第一项。

- [ ] **Step 6: 实现注册身份选择**

form 增加 `role:'student'`；注册模式显示学生/老师单选按钮，payload 仅在 register 模式增加 role。保持现有登录布局与移动端样式。

- [ ] **Step 7: 运行前端测试和构建**

Run:

```powershell
npm test -- --run src/views/profile/ChatView.test.js src/views/auth/LoginView.test.js src/views/api-integration.test.js
npm run build
```

Expected: 测试 PASS；Vite build 0 errors。

- [ ] **Step 8: 提交**

```powershell
git add frontend/src/router/index.js frontend/src/views/profile/ChatView.vue frontend/src/views/profile/ChatView.test.js frontend/src/views/auth/LoginView.vue frontend/src/views/auth/LoginView.test.js frontend/src/views/api-integration.test.js
git commit -m "feat: connect realtime chat experience"
```

### Task 9: 接口文档、Postman 50 请求与共享环境

**Files:**
- Modify: `docs/backend/一笔一划接口文档-V1.0.md`
- Modify: `README.md`
- Modify: `scripts/postman/generate_collections.py`
- Modify: `scripts/postman/validate_collections.py`
- Modify: `scripts/postman/test_collection_contracts.py`
- Modify: `docs/backend/postman/消息与聊天接口.postman_collection.json`
- Create: `docs/backend/postman/OneStroke-Local.postman_environment.json`

**Interfaces:**
- Produces: 精确 10 Collection、50 REST requests、32 implemented mappings、18 planned markers。

- [ ] **Step 1: 先更新失败的 Postman 契约测试**

新增测试断言：消息 Collection 14 请求、全部无待实现标记、包含 friend category、accept 保存 conversationId、发送消息包含 clientMessageId、共享环境含 baseUrl/token。

```python
self.assertEqual(len(generator.notification_chat_collection()["item"]), 14)
self.assertFalse(any("【待实现】" in item["name"] for item in items))
self.assertEqual(environment["values"][1]["key"], "token")
```

- [ ] **Step 2: 运行 Postman 测试确认 RED**

Run: `python -m unittest scripts.postman.test_collection_contracts`

Expected: FAIL，当前消息 Collection 只有 6 请求且仍标记待实现。

- [ ] **Step 3: 更新生成器的 14 请求**

请求顺序固定为：

```text
通知列表
标记单条通知已读
全部通知已读
搜索用户
发送好友申请
好友申请列表
接受好友申请
拒绝好友申请
好友列表
删除好友
会话列表
获取会话消息
发送消息
标记会话已读
```

变量增加 `friendUserId=2`、`friendRequestId=1`、`conversationId=1`、`notificationId=1`。accept 的测试脚本成功时保存 `data.conversationId`。

发送消息 body：

```json
{
  "clientMessageId": "postman-message-001",
  "type": "text",
  "content": "好的！明天见",
  "image": null
}
```

- [ ] **Step 4: 修复跨 Collection Token 作用域**

登录/注册保存脚本改为：

```javascript
if (pm.environment && pm.environment.name) {
    pm.environment.set("token", json.data.token);
}
pm.collectionVariables.set("token", json.data.token);
```

创建可导入 Environment v2.1：

```json
{
  "name": "OneStroke Local",
  "values": [
    {"key":"baseUrl","value":"http://localhost:8080/api","enabled":true},
    {"key":"token","value":"","enabled":true}
  ],
  "_postman_variable_scope": "environment"
}
```

- [ ] **Step 5: 更新 validator 精确常量和 shapes**

```python
EXPECTED_COLLECTIONS["消息与聊天接口.postman_collection.json"] = 14
EXPECTED_REQUEST_COUNT = 50
EXPECTED_CONTROLLER_COUNT = 32
EXPECTED_PENDING_COUNT = 18
```

完整 manifest 加入 8 个新增路径；为搜索、申请列表、通知 items 定义 nested shapes；controller regex 继续覆盖 3 个新增 Controller 的 14 映射。

- [ ] **Step 6: 重新生成并运行严格验证**

Run:

```powershell
python scripts/postman/generate_collections.py
python scripts/postman/validate_collections.py
python -m unittest scripts.postman.test_collection_contracts
```

Expected: `Validated 10 collections, 50 requests, 32 implemented controller mappings covered, and 18 planned markers.`；所有契约测试 PASS。

- [ ] **Step 7: 更新接口文档和 README**

接口文档第 7 节改为已实现，逐项记录 14 REST 请求、role、STOMP 端点/队列、clientMessageId、图片发送顺序。README 增加导入 Environment、先选择环境再登录、两个测试账号和本地 WebSocket 说明。

- [ ] **Step 8: 提交**

```powershell
git add docs/backend/一笔一划接口文档-V1.0.md docs/backend/postman/消息与聊天接口.postman_collection.json docs/backend/postman/OneStroke-Local.postman_environment.json README.md scripts/postman/generate_collections.py scripts/postman/validate_collections.py scripts/postman/test_collection_contracts.py
git commit -m "docs: publish messaging and chat contracts"
```

提交前运行 `git diff --cached --name-only`，确认没有用户原有后端结构文档改动被意外带入。

### Task 10: 当前 MySQL 升级、全量验证与双账号验收

**Files:**
- Verify only after migration; code changes only when a failing test identifies a root cause.

**Interfaces:**
- Consumes: Tasks 1-9 完整实现。
- Produces: 当前机器 MySQL、后端、前端、Postman 和实时双账号可用证据。

- [ ] **Step 1: 记录当前数据库并应用非破坏迁移**

先只读统计已有表和用户数，然后通过 Docker 容器内部环境变量执行，命令不得打印密码：

```powershell
docker exec SpringBoot sh -lc 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -N -e "select count(*) from onestroke.users"'
Get-Content -Raw backend/src/main/resources/db/migration/V2__messages_chat_friends.sql | docker exec -i SpringBoot sh -lc 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" onestroke'
```

Expected: ALTER/CREATE 成功，已有用户数不减少。

- [ ] **Step 2: 验证数据库约束和表**

```powershell
docker exec SpringBoot sh -lc 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -N -e "select column_name from information_schema.columns where table_schema=\"onestroke\" and table_name=\"users\" and column_name=\"role\"; select table_name from information_schema.tables where table_schema=\"onestroke\" and table_name in (\"friend_requests\",\"friendships\",\"notifications\",\"conversations\",\"conversation_members\",\"chat_messages\") order by table_name"'
```

Expected: role 一行，6 张表全部列出。

- [ ] **Step 3: 后端新鲜全量验证**

Run from `backend/`:

```powershell
mvn test
```

Expected: 0 failures、0 errors；真实 OSS smoke 可在未注入环境变量时按既有规则 skipped。

- [ ] **Step 4: 前端新鲜全量验证**

Run from `frontend/`:

```powershell
npm test
npm run build
```

Expected: 全部 Vitest PASS；Vite build 0 errors。

- [ ] **Step 5: Postman 与范围验证**

Run from repo root:

```powershell
python scripts/postman/validate_collections.py
python -m unittest scripts.postman.test_collection_contracts
git diff --check
git grep -n -E 'LTAI[A-Za-z0-9]+|ACCESS_KEY_SECRET\s*[:=]\s*[^<$]' -- . ':!docs/superpowers'
```

Expected: 10/50/32/18 精确通过；无新增真实凭据匹配。

- [ ] **Step 6: 启动前后端并进行双账号实际验收**

账号 A 使用 student，账号 B 使用 teacher，在两个独立浏览器会话中完成：

```text
A 搜索 B -> A 发送申请 -> B 无刷新收到好友申请
-> B 接受 -> A/B 无刷新出现会话
-> A 发文本 -> B 实时收到
-> B 上传 PNG 并发送 -> A 实时收到图片消息
-> A 打开会话 -> unreadCount 归零
-> 两端刷新 -> 会话和历史仍存在
```

记录 REST 状态、STOMP 事件类型和 UI 可见结果，不记录 JWT 或 AccessKey。

- [ ] **Step 7: 核对提交与用户改动保护**

```powershell
git log --oneline --decorate -12
git status --short
git diff --cached --name-only
```

Expected: Task 0 的 POJO 重构保持为独立基线提交；功能提交边界清晰，本地 OSS 配置和无关文档仍未被纳入任何提交。

- [ ] **Step 8: 最终审查与分支收尾**

使用 `superpowers:requesting-code-review` 做整分支审查；修复所有重要问题并重跑 Steps 3-6。全部新鲜验证通过后使用 `superpowers:finishing-a-development-branch` 让用户选择本地合并、PR、保留或丢弃分支。
