# OneStroke AI 应用开发 4 周训练入口

这套材料的目标不是让你记住项目介绍，而是让你能够在不使用 AI 生成答案或代码的情况下：

1. 画出请求、数据库、模型和消息调用链；
2. 解释数据结构、事务边界和失败场景；
3. 独立修改一个相关功能并补充测试。

## 使用规则

- 每天 1.5–2 小时，每周 5 天。
- 每次训练前关闭 AI 对话窗口，只允许使用 IDE 跳转、项目搜索、测试输出和官方文档。
- 先填写当天的“我的答案”，再打开对应主题文档中的参考答案。
- 参考实现不能作为个人独立开发证据。本分支中的重试进度、`pointercancel` 和冲突载荷检测均属于 AI 生成的参考实现。
- 每周验收不过，不进入下一周。

## 开始前

```powershell
git branch --show-current
git status --short
cd backend
mvn '-Dtest=PracticeEvaluationAsyncContractTests,PracticeEvaluationProcessorIntegrationTests,ChatIntegrationTests' test
cd ..\frontend
npm test -- --run src/views/practice/practiceEvaluation.test.js src/views/practice/practiceCanvasExport.test.js src/api/modules.test.js
```

不要执行 `git reset --hard` 或覆盖当前未提交修改。不要打开、复制或提交 `backend/src/main/resources/application.yml`。

## 20 天执行表

| 天 | 主题 | 当天必须留下的产物 | 通过标准 |
|---|---|---|---|
| 1 | 浏览器请求观察 | Network 请求表 | 能解释 202 和轮询 |
| 2 | Spring 请求分层 | 第一版调用链 | 能定位四类校验 |
| 3 | 评测数据结构 | 表关系图、状态机 | 能判断任意任务下一步 |
| 4 | Worker 与模型 | 完整模型调用链 | 能复述 multipart 与落库 |
| 5 | AI 链路闭卷 | 30 分钟录音/笔记 | 链路节点正确率 ≥80% |
| 6 | Worker 并发领取 | 双 Worker 时序图 | 能解释原子 claim |
| 7 | 重试与迁移 | 失败矩阵、MySQL 验证记录 | 能区分可重试错误 |
| 8 | 后端测试 | Given/When/Then 表 | 能独立补身份校验测试 |
| 9 | 重试进度练习 | 测试设计 | 能先写出失败测试 |
| 10 | 重试进度复盘 | diff 讲解 | 能解释接口兼容性 |
| 11 | Canvas 采点 | `Point[][]` 示例 | 能解释四个字段来源 |
| 12 | 序列化与 PNG | 两笔轨迹推演 | 能区分位图和轨迹 |
| 13 | 练习档案 | 端到端档案链 | 能解释部分失败 |
| 14 | pointercancel | 状态迁移表 | 能先写纯函数测试 |
| 15 | Canvas 复盘 | diff 讲解 | 能解释数据不变量 |
| 16 | 消息幂等 | 请求/数据库链路 | 能解释唯一约束 |
| 17 | 事务后事件 | 成功/回滚分支图 | 能解释 afterCommit |
| 18 | 并发测试 | 2/5/10/20 测试说明 | 能解释证据边界 |
| 19 | 冲突载荷 | diff 讲解 | 能解释同键同语义 |
| 20 | 闭卷答辩 | 评分表、录音、独立 commit | 三条链路均达标 |

## 主题资料

- [AI 评测链路（Day 1–10）](./01-ai-evaluation.md)
- [Canvas 与练习档案（Day 11–15）](./02-canvas-practice-record.md)
- [消息可靠性（Day 16–19）](./03-message-reliability.md)
- [Day 20 答辩、评分表与未解迁移题](./04-final-assessment.md)

## 每日记录模板

复制下面内容到你自己的学习日志：

```markdown
# Day N

- 日期：
- 实际用时：
- 今天关闭 AI 的时间段：

## 我先画出的链路/写出的答案

## 我实际查看的代码入口

## 我运行的命令和结果

## 我原先理解错的地方

## 今日验收

- [ ] 能脱稿画图
- [ ] 能解释数据与失败场景
- [ ] 能解释测试为什么有效
- [ ] 未查看参考答案前完成第一次作答
```

## 每周固定产物

每条链路建立一个文件夹，保留：

- `chain.md`：自己画的 Mermaid 或纸质图照片；
- `data.md`：数据结构、表和状态机；
- `failures.md`：至少五个失败场景；
- 一个仅由本人完成、包含测试的 Git commit。

