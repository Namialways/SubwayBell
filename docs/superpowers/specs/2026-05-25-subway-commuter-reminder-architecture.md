# 地铁通勤提醒器技术架构建议

日期：2026-05-25

## 1. 目标

为地铁通勤提醒器选择一套主流、可维护、可扩展的 Android 技术架构，满足以下要求：

- 线路、站点、时刻表、换乘关系可长期维护
- UI 编辑器和运行态共享同一套数据模型
- 支持离线使用
- 支持高准确度提醒
- 支持后续扩展更多线路、更多日历规则、更多纠偏策略

## 2. 总体建议

推荐技术栈：

- Kotlin
- Jetpack Compose
- MVVM + 单向数据流
- Hilt
- Room
- DataStore
- Coroutines + Flow
- Navigation Compose
- Foreground Service
- Fused Location Provider
- kotlinx.serialization
- WorkManager

这是一套当前 Android 上比较主流的组合，适合中长期维护。

## 3. 架构原则

1. UI 和业务逻辑分离
2. 数据和展示分离
3. 时刻表、线路、站点、路线方案统一建模
4. JSON 只是编辑器数据的导入导出格式，不是另一套独立系统
5. 乘车过程中的提醒状态必须由独立状态机管理
6. 用户可见文案统一中文化；底层协议、持久化字段和内部标识保持稳定英文，展示层和校验层负责把字段语义翻译成中文。

## 4. 推荐分层

### 4.1 UI 层

- Jetpack Compose 负责页面
- ViewModel 持有界面状态
- 页面只发事件，不直接操作数据源

适合承载：

- 首页
- 路线管理页
- 线路编辑页
- 设置页

### 4.2 领域层

核心业务抽成独立的 `RouteSessionEngine` 或同类状态机。

它负责：

- 判断当前处于哪一段路线
- 判断是否需要提醒
- 自动推断方向
- 处理换乘纠偏
- 处理工作日/周末/节假日时刻表切换

这一层不依赖 UI，便于测试和扩展。

### 4.3 数据层

建议拆成以下来源：

- Room：线路、站点、站序、换乘关系、方案、时刻表
- DataStore：全局轻量设置
- JSON 导入导出：备份、恢复、分享

## 5. 推荐模块划分

建议采用轻量多模块，而不是把所有内容塞进一个大模块。

- `app`
- `core:common`
- `core:data`
- `core:ui`
- `feature:home`
- `feature:editor`
- `feature:settings`
- `feature:session`

如果前期想更快，也可以先包级分层，后续再拆模块；但从维护性看，直接多模块更稳。

## 6. 关键技术选型

### 6.1 UI

推荐 `Jetpack Compose`。

原因：

- 适合手机端快速构建编辑器和运行页
- 状态驱动界面天然适配单向数据流
- 后续维护比 XML 更统一

### 6.2 状态管理

推荐 `ViewModel + StateFlow`。

原因：

- Compose 适配良好
- 状态变化清晰
- 便于测试和调试

### 6.3 依赖注入

推荐 `Hilt`。

原因：

- Android 官方推荐路线
- 能降低 Repository、UseCase、Service 之间的耦合
- 后期扩展更容易

### 6.4 本地存储

推荐 `Room + DataStore` 组合。

- `Room`：结构化业务数据
- `DataStore`：全局偏好设置

### 6.5 JSON

推荐 `kotlinx.serialization`。

原因：

- Kotlin-first
- 与数据模型贴合
- 便于导入导出、版本升级和字段演进

### 6.6 后台与提醒

推荐：

- `Foreground Service`：运行中的通勤会话
- `Fused Location Provider`：定位
- `WorkManager`：补偿任务、导入校验、重启恢复

不要把 `WorkManager` 当作高频提醒主循环，它更适合后台补偿。

## 7. 核心运行模型

应用运行时建议抽象成一个状态机。

状态输入：

- 当前时间
- 当前定位
- 当前路线方案
- 当前时刻表日历类型
- 用户开始/暂停/停止操作

状态输出：

- 当前段
- 下一提醒点
- 是否已经换乘
- 是否需要震动或铃声

### 状态流示意

```mermaid
flowchart TD
    A[用户选择路线方案] --> B[开始会话]
    B --> C[加载线路与时刻表]
    C --> D[推断当前方向]
    D --> E[进入运行状态]
    E --> F[时刻表驱动提醒]
    E --> G[换乘窗口定位纠偏]
    F --> H[震动/铃声提醒]
    G --> D
    H --> I[继续下一段]
```

### 7.1 会话启动数据链路

当前实现采用以下启动链路：

1. 首页选择常用路线后，通过 Navigation 参数把 `routeId` 传入会话页。
2. `SessionViewModel` 读取 `routeId` 和当前权限状态，权限满足前台启动条件时启动 `RouteSessionService`。
3. `RouteSessionService` 先进入前台服务并让 `RouteSessionController` 进入 `Preparing`，再异步加载本地数据。
4. `DefaultSessionPlanRepository` 从 `SubwayArchiveRepository` 导出当前 Room/DataStore 快照。
5. `SessionPlanFactory` 把 archive 映射为领域对象，并交给 `RouteSessionPlanner` 生成 `RouteSessionPlan`。
6. 计划生成成功后调用 `loadRouteData(settings, segments, calendarProfileId)`，状态机进入 `Running`；数据缺失或时刻表不完整时进入 `Error`。

这个链路保证 UI 配置、JSON 导入和运行时提醒使用同一套数据结构。

定位纠偏链路：

1. 状态机根据站点进度或时刻表 tick 触发换乘提醒。
2. `RouteSessionController` 处理 `EnableTransferLocationCorrection` effect，并把会话推进到 `TransferWindow`。
3. `SessionLocationCorrectionCoordinator` 在该窗口内启动 `LocationClient.locationUpdates()`，间隔使用设置里的 `locationTickSeconds`。
4. `SessionLocationCorrectionMapper` 使用站点坐标和半径，将原始 `LocationSample` 转换为 `TransferLocationSample`。
5. 多个有效样本确认换乘后，controller 自动发送 `NextSegmentStarted`，会话回到下一段 `Running`。
6. 坐标缺失或定位不可用时，发送 `LocationUnavailable`，继续使用时刻表推算。

同一批定位样本也会先尝试匹配当前段内的站点半径；命中站点时，controller 会发送带实际时间的 `StationProgress`。领域状态机据此更新 `delayOffsetSeconds`，后续提醒继续按“计划时间 + 偏移”递推。

终点纠偏复用同一条定位管线：

1. 会话进入 `ApproachingDestination` 或 `Alerting` 后启动短窗口采样。
2. mapper 判断当前位置是否进入当前段 `targetStationId` 的半径。
3. 命中后调用 `DestinationReached`，会话进入 `Completed`。

## 8. 数据流建议

推荐把数据流做成单向：

1. UI 发出用户事件
2. ViewModel 转交给 UseCase 或状态机
3. 领域层更新状态
4. Repository 读写 Room / DataStore
5. UI 观察 StateFlow 并刷新

这样可以避免页面与底层数据互相直接耦合。

## 9. 数据建模建议

建议统一建模以下对象：

- `Line`
- `Station`
- `StationGroup`
- `TransferRelation`
- `TimetableProfile`
- `RoutePreset`
- `SessionState`

其中：

- `Station` 是某条线路上的节点
- `StationGroup` 是同一个物理站的归属组
- `RoutePreset` 是常用路线方案
- `TimetableProfile` 是工作日/周末/节假日等日历表

## 10. 线路编辑器实现建议

图形化编辑器是这个项目的重要组成部分。

建议实现方式：

- 左侧或上方显示线路列表
- 中间显示线路节点序列
- 点击节点后，在侧边或下方编辑节点属性
- 节点支持新增、删除、拖动排序
- 线路支持新增、删除、复制

移动端默认上下布局，空间足够时再切左右布局。

## 11. 时刻表和日历处理

建议将时刻表拆成多个 profile：

- 工作日
- 周末
- 节假日
- 特殊运营日

自动识别日期类型为默认逻辑，必要时允许手动覆盖。

这部分应该放在领域层，而不是 UI 里临时判断。

## 12. 定位策略

定位只做纠偏，不做唯一依据。

建议策略：

- 平时由时刻表驱动
- 到换乘站前后进入定位窗口
- 高精度判断是否换乘成功
- 仅在关键窗口增强定位频率

不建议全程高频轮询。

## 13. 存储策略

建议用 `Room` 作为本地真相源。

持久化对象优先存到 Room：

- 线路
- 节点
- 换乘关系
- 方案
- 时刻表

`DataStore` 只存轻量偏好：

- 默认提醒方式
- 默认提前站数
- 默认日历类型
- 上次使用方案

JSON 导入导出作为数据交换层。

## 14. 测试重点

优先测试这些核心点：

- 方向自动推断
- 工作日/周末/节假日 profile 选择
- 换乘状态机
- JSON 导入导出一致性
- 路线编辑增删改排序
- 提醒触发时机

## 15. 结论

推荐采用：

- `Compose + MVVM + UDF`
- `Hilt`
- `Room + DataStore`
- `Coroutines + Flow`
- `Foreground Service + Fused Location Provider`
- `kotlinx.serialization`

整体思路是把 UI、业务状态机、数据存储、后台会话拆开，各自负责一件事。

这套架构对当前项目比较合适，既是主流方案，也方便后续继续扩展换乘规则、线路编辑能力和更多时刻表类型。
