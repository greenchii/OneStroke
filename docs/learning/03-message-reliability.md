# 消息可靠性训练（Day 16–19）

## Day 16：请求与数据库链路

```mermaid
sequenceDiagram
    participant C as 客户端
    participant S as ChatService
    participant DB as MySQL
    participant E as STOMP Publisher

    C->>S: POST message + clientMessageId
    S->>DB: 校验会话成员和好友关系
    S->>DB: 按 senderId + clientMessageId 查询
    alt 已存在且载荷一致
        DB-->>S: 原消息
        S-->>C: 200 原消息
    else 已存在但载荷不同
        S-->>C: 409 conflict
    else 不存在
        S->>DB: INSERT（唯一约束兜底）
        S->>DB: 更新会话摘要
        S-->>C: 200 新消息
        DB-->>E: 事务提交后发布
    end
```

`clientMessageId` 由客户端生成，是因为客户端最清楚“这次点击发送”和网络重试是不是同一业务操作。服务端数据库自增 ID 只能在插入后产生，无法帮助第一次插入前的重试去重。

## 幂等数据不变量

- 同一发送者、同一 `clientMessageId`、同一规范化载荷：返回同一消息。
- 同一键、不同会话/类型/正文/图片：409。
- 无论多少重复请求，数据库最多一条消息。
- 重复或冲突请求不得更新会话摘要、未读数或发布新事件。

只做“插入前查询”不够：两个线程可能同时查询为空，然后同时插入。数据库唯一约束决定唯一 winner，loser 捕获冲突后再锁定查询 winner。

## Day 17：事务提交后事件

```mermaid
flowchart TD
    A[事务内插入消息] --> B{事务结果}
    B -->|commit| C[afterCommit 回调]
    C --> D[向每个用户 STOMP 目的地发布]
    B -->|rollback| E[不发布事件]
```

如果先推送再提交，数据库随后回滚，浏览器会短暂看到一条永远查不到的幽灵消息。`afterCommit` 保证事件只描述已经持久化的事实。

边界：当前证据只证明服务端能在提交后发布事件，不等于所有浏览器页面已经实现并验证 STOMP 订阅、断线重连和消息补偿。

## Day 18：并发测试怎么读

2/5/10/20 档测试包含：

1. `CyclicBarrier` 让多个请求尽量同时起跑；
2. 每个请求使用同一发送者和 `clientMessageId`；
3. 收集所有 HTTP 状态；
4. 查询数据库确认最终只有一条；
5. 当前实测所有请求成功，`conflict=0`、`persisted=1`。

它不能证明：无限并发、跨多台真实应用实例、网络分区、数据库故障或浏览器订阅完整性。

## Day 19：冲突载荷参考实现

本分支已经把两条重复路径统一为同一语义：

- 插入前查到 existing：比较会话、类型、正文和图片；
- 并发插入失败后查到 winner：执行相同比较；
- 相同载荷返回原消息；不同载荷抛出稳定 409；
- 冲突分支不触碰会话摘要和事件发布。

这是 AI 生成的参考答案，不能计入个人独立 commit。真正验收请完成迁移题 C。

## 自测问题

1. 为什么唯一键不能只用 `clientMessageId`？
2. 为什么比较前要对正文和 URL 做 trim？
3. 为什么同键但不同 conversation 也必须冲突？
4. 409 与 500 分别向客户端表达什么？
5. 为什么测试 `persisted=1` 仍不足以证明没有重复事件？

