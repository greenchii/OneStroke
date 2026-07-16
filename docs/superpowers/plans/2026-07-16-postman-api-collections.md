# 一笔一划 Postman 接口测试集合 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 生成并验证 10 个可直接导入 Postman 的 Collection v2.1 文件，完整覆盖接口文档中的 42 个请求。

**Architecture:** 使用一个 Python 生成脚本集中定义公共变量、认证、断言脚本和 10 个模块的请求清单，再将最终静态 JSON 输出到 `docs/backend/postman/`。使用独立 Python 契约测试从接口文档、控制器和生成结果三侧核对文件数、请求数、方法、路径、认证与 Postman 顶层结构。

**Tech Stack:** Python 3 标准库、JSON、Postman Collection v2.1、PowerShell、Spring MVC Controller 映射。

## Global Constraints

- 输出目录固定为 `docs/backend/postman/`。
- 输出 10 个 UTF-8 中文文件名的 Postman Collection v2.1 JSON 文件。
- `baseUrl` 默认值固定为 `http://localhost:8080/api`。
- 登录和注册成功后自动保存 `data.token`；其他请求统一使用 `Bearer {{token}}`。
- 已实现接口执行成功时校验 `code === 0` 和关键数据结构。
- 待实现接口名称添加 `【待实现】`，同时保留最终成功契约断言。
- 10 个文件内请求数合计必须为 42；当前 17 个 Controller 映射必须全部覆盖。
- 不修改现有后端源码，不包含用户工作区中的其他未提交改动。

---

## File Structure

- Create: `scripts/postman/generate_collections.py` — 定义 Collection 构造器、公共测试脚本、42 个请求元数据并生成静态 JSON。
- Create: `scripts/postman/validate_collections.py` — 验证 JSON、Postman 结构、请求总数、方法路径、变量、认证和控制器覆盖。
- Create: `docs/backend/postman/用户相关接口.postman_collection.json` — 认证、当前用户、资料和密码请求。
- Create: `docs/backend/postman/首页统计与打卡接口.postman_collection.json` — 学习概览和打卡请求。
- Create: `docs/backend/postman/课程接口.postman_collection.json` — 课程列表、详情和课时请求。
- Create: `docs/backend/postman/练字记录接口.postman_collection.json` — 练字记录 CRUD 子集和练习提示请求。
- Create: `docs/backend/postman/作品接口.postman_collection.json` — 作品列表、创建和删除请求。
- Create: `docs/backend/postman/交流社区接口.postman_collection.json` — 帖子、点赞、评论和热门话题请求。
- Create: `docs/backend/postman/消息与聊天接口.postman_collection.json` — 通知、会话和消息请求。
- Create: `docs/backend/postman/作业与批改接口.postman_collection.json` — 作业、提交和批改请求。
- Create: `docs/backend/postman/周边商城接口.postman_collection.json` — 分类、横幅、商品和购物车请求。
- Create: `docs/backend/postman/文件上传接口.postman_collection.json` — multipart 文件上传请求。

### Task 1: 建立失败的 Collection 契约测试

**Files:**
- Create: `scripts/postman/validate_collections.py`
- Read: `docs/backend/一笔一划接口文档-V1.0.md`
- Read: `backend/src/main/java/com/onestroke/onestroke/controller/*.java`

**Interfaces:**
- Consumes: Postman 输出目录和当前 Spring Controller 源码。
- Produces: 退出码为 0/1 的命令行校验器；成功时打印文件数、请求数和控制器覆盖数。

- [ ] **Step 1: 编写预期文件和请求数量校验**

在 `validate_collections.py` 中声明 10 个精确文件名及其请求数：用户 5、首页统计与打卡 4、课程 3、练字记录 4、作品 3、交流社区 5、消息与聊天 6、作业与批改 4、周边商城 7、文件上传 1。脚本对每个文件执行 `json.loads(path.read_text(encoding="utf-8"))`，并断言 `info.schema` 等于 Postman v2.1 schema、`item` 为数组、合计请求数为 42。

接口文档逐项复核后的实际总数是 42（5+4+3+4+3+5+6+4+7+1），以 42 为唯一验收值。

- [ ] **Step 2: 编写请求方法和路径提取校验**

实现 `normalize_path(raw_url: str) -> str`，去掉 `{{baseUrl}}`、QueryString 并把 `{{courseId}}` 等变量统一为 `{id}` 形态；遍历每个请求收集 `(method, path)`。至少显式断言以下映射存在：`POST /auth/login`、`GET /auth/me`、`GET /statistics/overview`、`POST /checkin`、`GET /courses/{id}/lessons`、`PUT /practice/records/{id}`、`DELETE /works/{id}`、`POST /files`。

- [ ] **Step 3: 编写认证、变量和待实现标识校验**

断言每个 Collection 包含 `baseUrl` 和 `token`；除 `/auth/login`、`/auth/register` 外的所有请求使用 `bearer` 认证且 token 值为 `{{token}}`；25 个待实现请求名称包含 `【待实现】`；登录和注册均包含设置 `token` 的 test event。

- [ ] **Step 4: 运行测试确认失败**

Run: `python scripts/postman/validate_collections.py`

Expected: FAIL，明确报告 `docs/backend/postman` 或第一个 Collection 文件不存在。

- [ ] **Step 5: 提交契约测试**

Run:

```powershell
git add scripts/postman/validate_collections.py
git commit -m "test: add Postman collection contract checks"
```

Expected: 只提交校验脚本。

### Task 2: 实现公共 Collection 生成能力和用户认证集合

**Files:**
- Create: `scripts/postman/generate_collections.py`
- Create: `docs/backend/postman/用户相关接口.postman_collection.json`
- Test: `scripts/postman/validate_collections.py`

**Interfaces:**
- Consumes: Python 字典形式的请求规格。
- Produces: `build_request(...) -> dict`、`build_collection(...) -> dict`、`write_collection(...) -> Path`，以及第一个可导入 Collection。

- [ ] **Step 1: 实现 URL、认证和请求体构造器**

实现 `build_request(name, method, path, implemented, body=None, query=None, variables=None, tests=None, save=None)`。URL 的 `raw` 使用 `{{baseUrl}}` 加路径，Path 变量使用双花括号；注册和登录写入 `noauth`，其余写入 Postman `bearer` auth。Raw JSON body 必须同时写入 `Content-Type: application/json` 和 `options.raw.language=json`。

- [ ] **Step 2: 实现公共测试脚本**

每个请求的 test event 包含可解析 JSON、`code`、`message` 和 Content-Type 断言；已实现接口在 2xx 时断言 `code === 0`。登录和注册在 `json.code === 0 && json.data && json.data.token` 时执行 `pm.collectionVariables.set("token", json.data.token)`。

- [ ] **Step 3: 定义用户相关 5 个请求**

按文档生成注册、登录、获取当前用户、更新个人资料【待实现】、修改密码【待实现】。Collection 变量包含 `baseUrl`、`token`、`account=demo`、`password=123456`；请求体字段与文档完全一致。

- [ ] **Step 4: 生成并做局部验证**

Run: `python scripts/postman/generate_collections.py --only 用户相关接口`

Expected: 创建 `docs/backend/postman/用户相关接口.postman_collection.json`，UTF-8 JSON 可解析，包含 5 个请求。

- [ ] **Step 5: 运行契约测试观察下一项失败**

Run: `python scripts/postman/validate_collections.py`

Expected: 用户集合相关断言通过，测试因首页统计与打卡文件不存在而失败。

- [ ] **Step 6: 提交生成器基础和用户集合**

Run:

```powershell
git add scripts/postman/generate_collections.py docs/backend/postman/用户相关接口.postman_collection.json
git commit -m "feat: add Postman authentication collection"
```

### Task 3: 生成所有已实现业务集合

**Files:**
- Modify: `scripts/postman/generate_collections.py`
- Create: `docs/backend/postman/首页统计与打卡接口.postman_collection.json`
- Create: `docs/backend/postman/课程接口.postman_collection.json`
- Create: `docs/backend/postman/练字记录接口.postman_collection.json`
- Create: `docs/backend/postman/作品接口.postman_collection.json`
- Test: `scripts/postman/validate_collections.py`

**Interfaces:**
- Consumes: Task 2 的 Collection 构造器。
- Produces: 覆盖当前 17 个 Controller 映射的 4 个新增 Collection；练字创建保存 `practiceRecordId`，作品创建保存 `workId`。

- [ ] **Step 1: 增加首页统计与打卡 4 个请求**

生成学习概览、今日打卡状态、执行打卡、打卡统计；执行打卡使用 `{ "note": "完成楷书练习 20 分钟" }`。分别校验 overview 数值字段及 checkin 的 `checked`、`days` 字段。

- [ ] **Step 2: 增加课程 3 个请求**

生成课程列表、课程详情、课程课时列表；Collection 变量 `courseId=1`；课程列表 Query 参数 `keyword`、`style`、`age` 默认保留并启用。分别校验数组、详情对象和课时数组。

- [ ] **Step 3: 增加练字记录 4 个请求**

生成列表、新增、更新、练习提示；Collection 变量 `practiceRecordId=1`。新增成功时保存返回记录 ID；更新请求复用该变量；请求体按文档示例填写完整字段。

- [ ] **Step 4: 增加作品 3 个请求**

生成列表、上传作品信息、删除作品；Collection 变量 `workId=1`。创建成功时保存返回 ID，删除请求复用该变量。

- [ ] **Step 5: 运行已实现接口覆盖测试**

Run: `python scripts/postman/generate_collections.py; python scripts/postman/validate_collections.py`

Expected: 校验器报告前 5 个文件通过、17 个 Controller 映射全部覆盖，并因待实现集合尚缺失而失败。

- [ ] **Step 6: 提交已实现业务集合**

Run:

```powershell
git add scripts/postman/generate_collections.py docs/backend/postman
git commit -m "feat: add implemented API Postman collections"
```

### Task 4: 生成未来接口集合

**Files:**
- Modify: `scripts/postman/generate_collections.py`
- Create: `docs/backend/postman/交流社区接口.postman_collection.json`
- Create: `docs/backend/postman/消息与聊天接口.postman_collection.json`
- Create: `docs/backend/postman/作业与批改接口.postman_collection.json`
- Create: `docs/backend/postman/周边商城接口.postman_collection.json`
- Create: `docs/backend/postman/文件上传接口.postman_collection.json`
- Test: `scripts/postman/validate_collections.py`

**Interfaces:**
- Consumes: Task 2 的 Collection 构造器。
- Produces: 25 个名称带 `【待实现】` 的未来请求及其最终成功契约断言。

- [ ] **Step 1: 增加交流社区 5 个请求**

使用 `postId=1`，生成帖子列表、发布帖子、点赞状态、评论列表和热门话题；保留分页和筛选 Query 参数；请求体采用文档示例。

- [ ] **Step 2: 增加消息与聊天 6 个请求**

使用 `notificationId=1`、`conversationId=1`，生成通知列表、单条已读、全部已读、会话列表、会话消息、发送消息；消息请求体支持 text 示例。

- [ ] **Step 3: 增加作业与批改 4 个请求**

使用 `assignmentId=1`、`submissionId=21`，生成作业列表、详情、提交、批改详情；作业列表保留 `status` Query 参数。

- [ ] **Step 4: 增加周边商城 7 个请求**

使用 `productId=1`，生成分类、横幅、商品列表、购物车、加入购物车、修改数量、删除商品；商品列表保留 `category` 和 `featured` Query 参数。

- [ ] **Step 5: 增加文件上传 1 个请求**

生成 `POST /files`；body 使用 `formdata`，其中 `file` 的类型为 `file`、`src` 为空数组，`scene` 为 text 且默认 `work`；不手工设置 multipart Content-Type，让 Postman 自动生成 boundary。

- [ ] **Step 6: 生成并运行完整契约测试**

Run: `python scripts/postman/generate_collections.py; python scripts/postman/validate_collections.py`

Expected: PASS，打印 `10 collections, 42 requests, 17 implemented controller mappings covered`。

- [ ] **Step 7: 提交未来接口集合**

Run:

```powershell
git add scripts/postman/generate_collections.py docs/backend/postman
git commit -m "feat: add planned API Postman collections"
```

### Task 5: 最终一致性验证

**Files:**
- Test: `scripts/postman/validate_collections.py`

**Interfaces:**
- Consumes: 全部生成结果。
- Produces: 以 42 个实际请求为准的验证报告。

- [ ] **Step 1: 运行 JSON 和契约校验**

Run: `python scripts/postman/validate_collections.py`

Expected: PASS，输出 `10 collections, 42 requests, 17 implemented controller mappings covered`。

- [ ] **Step 2: 检查 Git 差异范围**

Run: `git status --short; git diff --check`

Expected: 无空白错误；本任务差异仅涉及 `scripts/postman/`、`docs/backend/postman/` 和两份 superpowers 文档，既有后端未提交改动保持不变。

- [ ] **Step 3: 提交最终校验器**

Run:

```powershell
git add scripts/postman/validate_collections.py
git commit -m "test: finalize Postman collection validation"
```

- [ ] **Step 4: 最终交付检查**

逐个用 `Get-Content -Raw | ConvertFrom-Json` 读取 10 个文件，并确认文件名、中文请求名、Collection Variables 和 multipart 文件字段在 PowerShell 中可见。
