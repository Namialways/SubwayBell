# 地铁时刻表编辑器设计
日期: 2026-05-26

## 1. 目标

把 `timetableProfiles` 和 `timetableSegments` 做成一个适合手机的本地编辑器。
它必须和现有 `SubwayBellArchive`、GUI 配置、JSON 导入导出共用同一套字段词表和校验规则。

这份文档只讲编辑器本身的界面、交互和架构边界，不重复 JSON 协议细节。协议本体沿用 `2026-05-26-subway-json-timetable-design.md`。

## 2. 结论

推荐采用“手机单页 + 宽屏双栏”的自适应布局。

- 手机竖屏默认上下布局
- 屏幕足够宽时自动切成左右双栏
- 线路切换用下拉框
- 日期类型切换优先用紧凑的分段控件，数量变多时退化为下拉框
- 站段列表和当前站段详情始终留在同一页

这是最主流、最省操作、也最适合频繁切换站段的方案。
不建议把主流程拆成多级页面，也不建议做抽屉式主编辑区。

## 3. 页面结构

### 顶部

- 线路选择
- `profile` 选择
- 搜索框
- 保存按钮
- 更多操作入口

### `profile` 头部

- `profile` 名称
- `ruleType`
- 是否默认
- 新增 / 复制 / 删除 `profile`

### 主体

- 按站点展开的区间耗时列表
- 当前站段详情面板
- 校验提示
- 快捷操作

站段列表不能直接展示 `fromStationId` / `toStationId`。用户看到的主文本必须是站名，例如“苹果园 -> 古城”；站序、是否换乘站、耗时和来源可以作为辅助信息。
内部 ID 只在 JSON 和调试链路中使用，不作为普通 UI 字段出现。

### 快捷操作

- 新增站段
- 在当前项前后插入
- 复制上一段
- 复制下一段
- 删除当前项

## 4. 交互流程

```mermaid
flowchart TD
    A["进入时刻表编辑器"] --> B["选择线路"]
    B --> C["选择 profile"]
    C --> D["按站点加载区间耗时"]
    D --> E["选中某一站段"]
    E --> F["在站段详情面板编辑"]
    F --> G["本地校验"]
    G --> H["保存到仓库"]
    C --> I["切换 profile 时重置 selectedSegmentId"]
```

关键规则:

- 切换线路或 `profile` 前，如果有未保存修改，要先提示
- 点中某条区间耗时后，站段详情面板立即更新，不跳页
- `selectedSegmentId` 只在当前 `selectedProfileId` 下生效，切换 `profile` 后要重置为当前 profile 的首段或空值
- 搜索结果既可以定位站点，也可以直接设为当前区间的起点站或终点站
- 保存前必须过统一校验
- 如果删除/修改会破坏连续性，要显示影响提示

### 4.1 用户视角展示规则

时刻表编辑器的展示单位是“站点 + 从该站出发的相邻区间耗时”：

- 每个站点按线路顺序显示为“序号 + 站名”
- 站点下显示从该站出发的区间，例如“苹果园 -> 古城”
- 每条区间显示运行耗时、数据来源和编辑入口
- 当前选中的区间在详情面板中用站名下拉框选择起点站和终点站
- 未匹配到当前线路站点时，UI 显示“未知站点”，不回退暴露内部 ID

这里的“时刻表”在当前实现中不是完整列车级发车表，而是提醒引擎直接使用的相邻站运行耗时。完整图片版列车时刻表后续如果接入，应继续先推导为相邻区间耗时，再补充列车级发车计划。

线路编辑器里的站点详情页可以作为站点范围的快捷入口：点击某个站点后，只展示和该站相关的相邻区间，例如上一站到本站、本站到下一站，并复用同一套 `TimetableProfile` / `TimetableSegment` 草稿和保存规则。这个入口服务于快速校准，不替代完整时刻表编辑页。

## 5. 数据草稿

编辑器不要直接驱动 DAO。
UI 先维护本地编辑状态，再通过仓库一次性写回。

建议的编辑状态边界:

```kotlin
data class TimetableEditorUiState(
    val lineId: String,
    val profiles: List<TimetableProfileDraft>,
    val selectedProfileId: String? = null,
    val selectedSegmentId: String? = null,
)

data class TimetableProfileDraft(
    val profileId: String,
    val profileName: String,
    val ruleType: TimetableRuleType,
    val isDefault: Boolean,
    val segments: List<TimetableSegmentDraft>,
)

data class TimetableSegmentDraft(
    val lineId: String,
    val profileId: String,
    val segmentId: String,
    val fromStationId: String,
    val toStationId: String,
    val direction: TravelDirection,
    val durationSeconds: Int,
)
```

映射关系保持很直:

- `TimetableEditorUiState` -> 当前线路下的 profile 列表和选中项
- `TimetableProfileDraft` -> `TimetableProfile`
- `TimetableSegmentDraft` -> `TimetableSegment`
- 保存结果 -> archive / Room

其中 `profileId` 和 `segmentId` 都是稳定标识，不让用户手工改。
`fromStationId` 和 `toStationId` 也不让用户手工输入，详情面板只提供站名下拉选择，保存时再映射回内部 ID。
`TimetableEditorUiState` 只是 UI 侧的组合态，不是新的存储协议。
`profiles` 列表就是同一条线路下并存的多个 profile，`selectedProfileId` 表示当前正在编辑哪一个。
`selectedSegmentId` 表示当前站段详情面板正在编辑哪一条站段，并且只属于当前 `selectedProfileId`。
`TimetableSegmentDraft` 显式携带 `lineId` / `profileId`，这样保存和校验都不用依赖外层隐式上下文。

## 6. 目录与架构建议

推荐把时刻表编辑器放进现有 `feature/editor` 的编辑体系里，作为同一条编辑面的独立子页。
它和现有线网编辑器是并列入口，但不拆成新的一级 feature。

建议分层:

- `core/domain`: `TimetableProfile`、`TimetableSegment`、运行时规划逻辑
- `core/data`: Repository、Validator、Archive 映射
- `feature/editor`: 线网编辑页、时刻表编辑页、ViewModel、UI、草稿态、保存交互

这样做的好处是:

- 线网编辑和时刻表编辑职责分开
- UI 逻辑不会直接碰数据库
- 后续增加导入、复制、批量修正时不容易把模块缠死

## 7. 校验规则

保存时要统一检查:

- `profileId` 唯一
- `segmentId` 唯一
- `durationSeconds > 0`
- `fromStationId` 和 `toStationId` 都存在
- 两端站点都属于当前线路
- `direction` 合法
- 同一线路、同一 `profile`、同一方向下的站段必须连续
- 环线要能闭合到起点
- `weekday`、`weekend`、`holiday`、`special` 这些规则类型要稳定保留
- `weekday` 和 `workday` 在导入和 UI 文案上视为同一语义的别名，但底层仍使用稳定枚举值
- `profile` 是编辑容器，`ruleType` 只是它的日历分类，二者不能混用

北京地铁的工作日和节假日两套时刻表，也应该直接作为 `profile` 切换项呈现出来。
界面上可以显示中文标签，但底层字段仍保持稳定字符串，方便 JSON 和 GUI 共用。

## 8. 不做什么

这一版不做:

- 自由拖拽画布
- 多文件时刻表格式
- 云同步
- 版本分支管理
- 复杂的可视化线路图编辑

先把“选线路、选 profile、改站段、保存”这条最常用路径打通。

## 9. 测试重点

- 切换线路时未保存草稿会被正确保护
- 切换 `profile` 时详情面板能跟着变
- 搜索能定位并补全站段
- 删除站段会正确提示影响范围
- 连续性校验能拦住坏数据
- 保存后的数据能和 archive round-trip 对上
- 手机竖屏和宽屏双栏都能稳定显示
- 切换 `profile` 时 `selectedSegmentId` 会被正确重置
- 从站点详情页修改相邻区间耗时后，会写回同一套时刻表草稿并标记为用户校准

## 10. 总结

GUI 草稿、JSON archive 和 Room 实体不是同一个类型，但它们共享同一套字段词表、校验规则和映射关系。
编辑器负责维护 `TimetableEditorUiState` 里的当前线路、profile 列表和选中项；仓库负责把这些状态落到 `TimetableProfile` / `TimetableSegment`，再继续写回 archive 和数据库。
这样既能保证 GUI 和 JSON 的一致性，也不会把 UI 层和持久化层绑成一个模型。
