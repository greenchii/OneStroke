# Canvas 与练习档案训练（Day 11–15）

## Day 11：轨迹结构

实际结构：

```json
{
  "strokes": [
    [
      { "x": 32, "y": 45, "t_ms": 0, "pressure": 0.62 },
      { "x": 38, "y": 52, "t_ms": 16, "pressure": 0.67 }
    ]
  ]
}
```

| 字段 | 来源 | 单位/语义 |
|---|---|---|
| `x/y` | pointer 相对 Canvas 可视区域坐标 | CSS 像素，保留两位小数 |
| `t_ms` | 当前事件时间减本笔起始时间 | 毫秒、非负整数 |
| `pressure` | PointerEvent.pressure | 设备不支持时为 0 |
| 外层数组 | 全部已完成笔画 | 保持笔画顺序 |
| 内层数组 | 一笔中的连续采样点 | 保持时间顺序 |

自己回答：为什么不能把全部点放进一个一维数组？为什么 `t_ms` 不是绝对时间？

## Day 12：位图和轨迹不是一回事

- PNG 是给用户、文件存储和模型看的最终像素。
- `strokes_json` 保留书写过程，可用于速度、停顿、压力或重新绘制。
- Canvas 的内部宽高可能带设备像素比，轨迹坐标来自可视区域；导出时需要按比例缩放。
- 空轨迹时可以回退绘制当前 Canvas；结构化轨迹存在时应按轨迹重绘白底深色图片。

推演练习：自己写两笔、每笔三个点的 JSON，在纸上标出绘制顺序、起点和终点。

## Day 13：练习档案链路

```mermaid
flowchart LR
    A[pointer 事件] --> B[当前笔画 currentStroke]
    B --> C[已完成笔画 strokeGroups]
    C --> D[strokes_json]
    C --> E[白底深色 PNG]
    E --> F[文件上传]
    D --> G[practice_record]
    F --> G
    G --> H[practice_evaluation]
    H --> I[模型结果]
```

必须能回答：

1. 图片上传成功、练习记录写入失败时可能留下孤儿文件；当前流程没有跨对象存储和数据库的分布式事务。
2. 刷新页面会丢失尚未保存的前端轨迹，但已保存的练习记录仍在数据库。
3. 离开页面会停止当前页面轮询，不会自动删除后端评测任务。
4. 轮询超时或网络失败不等于模型任务失败，应区分传输故障和业务状态。

## Day 14–15：pointercancel 参考实现

状态不变量：只有正常结束的笔画可以进入 `strokeGroups`；被系统取消的进行中笔画必须被丢弃。

| 事件 | currentStroke | strokeGroups | drawing |
|---|---|---|---|
| pointerdown | 新数组 | 不变 | true |
| pointermove | 追加采样点 | 不变 | true |
| pointerup | 清空 | 追加完整笔画 | false |
| pointercancel | 清空 | 不变 | false |
| 清空画布 | 清空 | 空数组 | false |

`pointercancel` 不能当作 `pointerup`：它常表示触控被系统手势、设备切换或浏览器接管，当前笔画可能不完整。

本分支的 `endStrokeCapture` 是参考答案。真正验收请做迁移题 B：独立实现“撤销上一笔”。

## 自测问题

1. 为什么测试状态转换时不需要真实 Canvas？
2. `pointerleave` 当前为什么仍会提交笔画？它与 cancel 的语义有什么不同？
3. 清空画布为什么还要把 `drawing` 设为 false？
4. 轨迹 JSON 正确是否能证明 PNG 正确？为什么？

