# AI 评测链路训练（Day 1–10）

## 先做题，后看答案

在查看本页后半部分前，先回答：

1. 用户点“保存练字”后发生了哪三个 HTTP 请求？
2. 为什么评测创建接口返回 202 而不是 200 加评分？
3. 哪张表代表用户练习，哪张表代表异步任务？
4. 两个 Worker 同时看到一条 pending 任务时，谁决定胜者？
5. 模型超时和模型返回错误 `target_char` 的处理为什么不同？

## Day 1：Network 观察表

在浏览器开发者工具中勾选 Preserve log，完成一次书写和保存。填写：

| 顺序 | Method + URL | 请求体 | Authorization | 状态码 | 响应关键字段 |
|---|---|---|---|---|---|
| 1 |  |  |  |  |  |
| 2 |  |  |  |  |  |
| 3 |  |  |  |  |  |

检查点：JWT 位于 `Authorization: Bearer ...`，不要把真实 token 写进学习笔记或截图。

## Day 2：代码追踪清单

按顺序使用 IDE 的“转到定义”，不要全文通读：

1. `PracticeView.vue` 中的 `savePractice`、`startEvaluation`、`pollEvaluation`；
2. `frontend/src/api/practice.js`；
3. `PracticeEvaluationController`；
4. `PracticeEvaluationServiceImpl`；
5. `PracticeEvaluationMapper` 和对应 XML；
6. `PracticeEvaluationProcessor`；
7. `HttpModelPracticeAnalysisClient`。

每到一层只回答四个问题：输入是什么、输出是什么、依赖谁、失败如何表示。

## Day 3：数据字典

| 字段 | 所属 | 含义 | 不应该混淆为 |
|---|---|---|---|
| `practice_id` | 两表关联 | 一次用户练习记录 ID | 模型任务 ID |
| `task_id` | 评测表 | 平台评测任务的公开 ID | 数据库自增 ID |
| `model_task_id` | 评测表 | GPU 模型返回的任务 ID | 平台 task_id |
| `idempotency_key` | 评测表 | `userId:practiceId` | 随机请求 ID |
| `course_id` | 两表 | 模型课程/参考包 | 前端页面路由 ID |
| `attempt_count` | 评测表 | 已被 Worker claim 的次数 | 剩余次数 |
| `result_json` | 评测表 | 清洗后的平台公开结果 | 模型原始响应 |
| `raw_result_json` | 评测表 | 审计用原始模型响应 | 直接给浏览器的数据 |
| `asset_urls_json` | 评测表 | 平台存储中的资源映射 | 模型私有 URL |

状态机：

```mermaid
stateDiagram-v2
    [*] --> pending: 创建任务
    pending --> running: Worker 原子 claim
    running --> succeeded: 身份校验、资源保存、结果落库成功
    running --> pending: 可重试故障且未达上限
    running --> failed: 不可重试或达到上限
    failed --> pending: 用户重新提交同一练习
```

## Day 4：完整调用链参考答案

```mermaid
sequenceDiagram
    participant U as 用户/浏览器
    participant V as PracticeView
    participant C as Controller/Service
    participant DB as MySQL
    participant W as Evaluation Worker
    participant M as GPU 模型服务
    participant S as 平台文件存储

    U->>V: 保存练字
    V->>C: 创建/更新 practice_record
    C->>DB: 保存练习档案
    V->>C: POST /api/v1/practice-evaluations
    C->>DB: 插入 pending 任务
    C-->>V: 202 + task_id + poll_after_ms
    W->>DB: 查询到期任务并原子 claim
    W->>S: 读取原始练习图
    W->>M: multipart(image, practice_id, course_id, target_char)
    M-->>W: 评分、反馈、能力、叠图与分割资源 URL
    W->>S: 下载并保存模型资源
    W->>DB: 保存公开结果、原始结果和平台资源 URL
    loop pending/running
        V->>C: GET /api/v1/practice-evaluations/{taskId}
        C->>DB: 按 taskId + userId 查询
        C-->>V: 状态/重试进度/结果
    end
```

202 的含义：服务器已经接受并持久化任务，但模型分析尚未完成。这样模型延迟或临时不可用不会长时间占用浏览器请求。

## Day 5–7：失败矩阵

| 场景 | 状态变化 | 重试 | 用户侧 | 保留内容 |
|---|---|---:|---|---|
| 模型超时/503 | running → pending | 最多 3 次 | 继续轮询并显示进度 | 原图、练习、任务 |
| 模型返回错误身份字段 | running → failed | 否 | 可重新分析 | 原图、练习、错误码 |
| 本地结果处理异常 | running → failed | 否 | 显示失败 | 原图、练习 |
| 并发创建同一练习评测 | 一个插入，另一方查询 winner | 不需要 | 返回同一 task_id | 单条任务 |
| 模型资源下载失败 | 根据异常分类失败 | 当前实现通常不可重试 | 无叠图结果 | 原练习保留 |

并发领取必须同时解释三层保护：

- Java 判断减少无意义工作，但不能解决竞态；
- 条件 `UPDATE ... WHERE status/时间符合` 完成原子 claim；
- 唯一约束阻止同一业务键重复落库。

## Day 7：真实 MySQL 迁移

H2 测试直接加载 `db/schema.sql`，不会证明 V9 能在已有 MySQL 表上执行。运行：

```powershell
powershell -ExecutionPolicy Bypass -File scripts/verify-v9-migration.ps1
```

把脚本输出、MySQL 版本、V9 执行结果记录到学习日志。不得使用生产数据库。

## Day 8：测试分层

| 工具 | 验证内容 | 不证明什么 |
|---|---|---|
| MockMvc | HTTP 契约、鉴权、JSON、状态码 | 真实浏览器行为 |
| Mockito Bean | 模型不同响应/异常下的平台行为 | 真实 GPU 服务可用性 |
| JdbcTemplate | 数据状态、唯一性、副作用 | MySQL 迁移一定可执行 |
| Vitest | 前端纯函数和接口组装 | 完整页面视觉正确 |

练习：遮住测试体，仅根据测试名写 Given/When/Then，再与实现核对。

## Day 9–10：参考功能说明

本分支已经提供“返回重试进度”的参考实现：

- GET 响应新增 `attempt_count`、`max_attempts`、`next_attempt_at`；
- 只有 pending 且还有剩余机会时公开 `next_attempt_at`；
- 旧响应缺少字段时前端退化为“AI 分析中，请稍候”；
- running 使用当前 attempt，pending 使用下一次 attempt 显示进度。

这段代码是参考答案，不能作为你的独立功能。真正验收请做最终文档中的迁移题 A。

