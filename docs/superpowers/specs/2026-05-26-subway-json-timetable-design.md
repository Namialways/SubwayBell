# 地铁 JSON 与时刻表编辑设计
日期: 2026-05-26

## 1. 目标

把当前项目里的三件事绑成同一套数据合同:

1. GUI 编辑
2. JSON 导入/导出
3. 时刻表与运行时提醒逻辑

核心原则只有一个: **UI 配置和 JSON 必须是一一对应的同一份模型**。  
GUI 不是另一套专用格式，JSON 也不是一份“导入时再翻译一次”的外部协议，而是项目的正式存档格式。

## 2. 推荐方案

我建议采用 **单一 archive 格式 + 分层编辑器草稿**。

### 方案 A: 单一 archive 格式 + GUI 草稿
推荐。

- `SubwayBellArchive` 作为唯一 JSON 合同
- GUI 在 `LineDraft` / `TimetableDraft` 之类的本地草稿上编辑
- 保存时再统一验证、统一落库
- 导入/导出都复用同一套校验规则

优点:
- 协议和 UI 不会漂移
- 字段修改只改一套
- 对路线上已有数据和依赖关系最友好

### 方案 B: 线路 JSON 和时刻表 JSON 拆成两个文件

- 看起来更细
- 但会让引用关系、导入顺序、版本迁移变复杂
- 后面容易出现“线路已改，时刻表还没跟上”的半套数据

### 方案 C: GUI 与 JSON 各自独立建模

- 短期实现快
- 长期维护最差
- 只要字段一变，就会产生双份适配成本

结论: 选方案 A。

## 3. 数据合同

当前 archive 已经包含这些顶层块:

- `exportedAt`
- `settings`
- `stationGroups`
- `lines`
- `transferRelations`
- `timetableProfiles`
- `timetableSegments`
- `directionOverrides`
- `routePresets`

这份设计不再另起新格式，而是继续扩展同一个 `SubwayBellArchive`。

`directionOverrides` 也属于 archive 的正式组成部分，不是只存在于运行时的临时记忆。
这意味着导入/导出、备份/恢复都要保留它；旧 archive 如果没有这个字段，按空列表处理。
`exportedAt` 是导出时写入的时间戳元数据，只用于记录文件生成时间，不参与业务状态计算；导入时保留原值，导出时由调用方传入。

### 顶层含义

- `exportedAt`: 导出文件时间戳
- `settings`: 全局提醒设置、定位节奏、日历模式、换乘/终点定位矫正开关
- `stationGroups`: 物理站点组
- `lines`: 线路及其顺序站点
- `transferRelations`: 换乘关系
- `timetableProfiles`: 工作日 / 周末 / 节假日 / 特殊日的时刻表组
- `timetableSegments`: 某条线路、某个 profile 下的相邻站段耗时
- `directionOverrides`: 运行时手动确认过的方向记忆
- `routePresets`: 常用通勤路线组合

### 字段原则

- 所有枚举都用字符串存储，不用 ordinal
- 所有 ID 都是稳定主键，不依赖显示名称
- GUI 和 JSON 用同一套字段名映射
- `schemaVersion` 必须保留
- 增加新 archive 字段时必须同步更新 `schemaVersion`
- 当前新导出使用 `schemaVersion = 2`
- 导入兼容 `schemaVersion = 1` 的旧 archive；如果旧 archive 缺少 `directionOverrides`，按空列表处理
- `ignoreUnknownKeys` 保持关闭，导入要严格
- JSON 字段名和枚举值继续使用稳定英文；导入校验错误、界面标签、按钮、通知等用户可见文案必须显示中文字段语义，不直接暴露 `stationId`、`profileId` 等内部字段名。

## 4. 结构关系

```mermaid
flowchart LR
    UI[Compose screens] --> Draft[GUI drafts]
    Draft --> Repo[Repository]
    Repo --> DB[(Room)]
    Repo --> Archive[SubwayBellArchive]
    Archive --> Codec[JSON codec]
    Archive --> Validator[Shared validator]
```

### 分层职责

#### `core/domain`

- 持有运行时模型
- 负责方向判定、时刻表选择、行程状态机

#### `core/data`

- 持有 archive、codec、validator、Room 映射
- 持有导入/导出和保存事务

#### `feature/editor`

- 持有线路编辑器、时刻表编辑器、导入导出入口的 ViewModel 和 UI
- 不直接碰数据库实体

## 5. 时刻表编辑模型

时刻表编辑器不做自由画布，也不做拖拽图。
它是一个 **按线路顺序展开的站段编辑器**。

### 页面结构

1. 线路列表
2. 线路详情
3. profile 切换
4. 方向切换
5. 站段顺序列表
6. 当前站段详情

### profile 规则

`timetableProfiles` 作为“日期类型”分组:

- `weekday` / `workday`
- `weekend`
- `holiday`
- `special`

UI 上可以显示中文标签，但底层仍然保持可导入导出的稳定字符串。

运行时选 profile 时:

- `calendarMode` 先决定期望 profile
- 找不到严格匹配时回退到 `isDefault = true`
- 仍找不到时取第一条 profile
- `weekday` 和 `workday` 视为同一个工作日语义的可导入别名，导入后归一为同一 ruleType
- 每个 ruleType 最多有一个 `isDefault = true`

### 站段规则

`timetableSegments` 表示某条线路在某个 profile 下的相邻站点耗时。

建议的编辑方式:

- 站段按线路站序展示
- 每条站段显示 `fromStationId -> toStationId`
- `direction` 明确保存为 `forward/backward`
- `durationSeconds` 可编辑
- 对同一条线同一个 profile，forward 与 backward 两个方向都要能够拼成完整连续链；如果是环线，最后一个站段必须闭合到起点

### 环线与支线

- 环线仍按线路已有站序展开，编辑器只负责顺序站段，不额外引入环形画布
- 支线 v1 仍保持 `branchType` 只读，不在时刻表页新增分支拓扑编辑
- 如果一条线本身有歧义，编辑器仍按已保存的站序编辑单条 traversal path，真正的方向确认留给运行时 `DirectionResolver`

不建议在 v1 里做:

- 自由拖拽站段图
- 自动猜测多跳区间
- 站段单独排序字段

站序已经存在，就让站序决定编辑顺序。

## 6. 运行时方向与编辑器方向

这里要分清两件事。

### 编辑器

编辑器保存的是时刻表事实:

- 哪条线
- 哪个 profile
- 哪一对相邻站点
- 方向
- 用时

它负责“写清楚数据”。

### 运行时

运行时方向判定继续交给 `DirectionResolver`:

- 默认根据起点 / 终点 / 线路顺序自动判断
- 支线或有歧义时可以要求一次人工确认
- 方向确认结果可通过 `DirectionOverride` 记忆

也就是说:

- 编辑器不替运行时做复杂推断
- 运行时不靠编辑器 UI 的临时状态

这会让“方向智能判定”和“时刻表编辑”彼此独立。

## 7. 导入 / 导出流程

### 导出

1. 从当前数据库读出完整 archive
2. 用 `SubwayBellJsonCodec` 编码
3. 输出为单个 JSON 文件

### 导入

1. 读取 JSON
2. 反序列化为 `SubwayBellArchive`
3. 用统一 validator 校验
4. 校验通过后通过 `SubwayArchiveRepository` 执行整包替换
5. 校验失败则不落库

导入必须对用户表现为原子操作:

- 不能出现“线路已写入，但 settings 还没写入”的可见半成品
- 如果底层存储不是单一事务，就必须引入恢复标记或等价机制，保证下一次启动时能识别未完成导入
- 导出必须只读取一致快照，不能拼接半次导入的 Room 和 Settings 状态

`directionOverrides` 也必须参与同一份 archive round-trip，不允许在导入导出时被静默丢弃。

### 导入策略

- 不做半自动合并
- 不做局部覆盖
- 不做“只导入线路，不导入时刻表”的碎片写入

原因很直接: 这类数据强引用很多，碎片导入最容易把引用链弄断。

## 8. 统一校验

导入和 GUI 保存必须共用同一套校验规则。

### 线路部分

继续沿用现有规则:

- 线路名不能为空
- 站点顺序必须连续
- 同一路线内站点 ID 不能重复
- `radiusMeters > 0`
- `latitude` / `longitude` 要么同时有值，要么同时为空
- `branchType` v1 只读继承
- `layoutMode` 必须合法

### 时刻表部分

建议校验:

- `profileId` 唯一
- `segmentId` 唯一
- `ruleType` 必须合法
- `direction` 必须合法
- `lineId` / `profileId` / `fromStationId` / `toStationId` 都必须引用存在对象
- 站段必须和当前线路站序相邻
- `durationSeconds > 0`
- 同一条线同一 profile 同一方向下，不允许重复同一对站点

### 方向覆盖部分

`directionOverrides` 也必须做引用完整性校验:

- `overrideId` 唯一
- `lineId`、`fromStationId`、`toStationId` 都必须引用存在对象
- `fromStationId` 和 `toStationId` 必须都属于 `lineId`
- `selectedDirection` 必须合法
- 同一条线下同一组 `lineId` + `fromStationId` + `toStationId` 不允许重复
- 发现悬空、过期或指向不存在对象的方向覆盖时，导入必须失败，不能静默丢弃

### 依赖影响

当线路删除或站点删除时，要重新计算影响摘要:

- 受影响的换乘关系
- 受影响的时刻表段
- 受影响的方向覆盖
- 受影响的常用路线

只有在用户明确确认后，才执行破坏性写入。

## 9. UI 结构

### 线路编辑页

继续保留现有的移动端模式:

- 线路列表页
- 单线路编辑页
- 节点详情不跳页

### 时刻表编辑页

推荐和线路编辑页同样采用“列表 + 详情”的单页结构:

- 顶部: 线路和 profile 切换
- 中部: 顺序站段列表
- 底部或侧边: 当前段详情

手机默认上下布局，屏幕足够宽时可切成左右布局。

### 导入 / 导出入口

建议放在设置页或数据管理页里:

- 导入 JSON
- 导出 JSON
- 恢复默认数据

## 10. 测试重点

优先覆盖:

- JSON codec roundtrip
- archive roundtrip preserves directionOverrides
- archive validator rejects dangling directionOverrides
- archive validator 失败路径
- 线路保存和时刻表保存共用校验
- 导入失败时不落库
- 导出结果和数据库一致
- 线路删除时正确列出受影响的时刻表段
- profile 切换和站段切换不会丢失当前编辑状态

## 11. 不做什么

v1 暂不做:

- 多文件 JSON 格式
- 云同步
- 自由画布式时刻表编辑
- 自动合并冲突
- 复杂版本迁移工具
- 运行时在线抓取地铁数据

## 12. 结论

这条线最稳的做法是:

- 用一个 `SubwayBellArchive` 作为唯一正式格式
- GUI、JSON、Room 三者都围绕同一套字段
- 线路编辑和时刻表编辑都走“草稿 -> 校验 -> 原子写入”
- 方向智能判定留给运行时，编辑器只负责存清楚事实数据

这样可以保证:

- 协议统一
- UI 简洁
- 后续字段调整代价低
- 导入导出和手动编辑不会越走越散
