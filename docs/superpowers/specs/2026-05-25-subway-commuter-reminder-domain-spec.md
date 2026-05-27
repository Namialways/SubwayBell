# 地铁通勤提醒器数据模型与状态机规格

日期：2026-05-25

## 1. 目的

本文档把产品讨论转成可开发规格，重点定义：

- 领域对象
- JSON 导入导出结构
- Room 存储结构
- 会话状态机
- 提醒触发规则
- 换乘与终点定位纠偏规则

目标是让 UI 配置、JSON 文件、数据库、提醒引擎共享同一套概念。

## 2. 领域对象

### 2.1 Line

表示一条地铁线路。

字段：

- `lineId`：线路唯一 ID
- `name`：线路名称，例如 `1号线`
- `color`：线路颜色
- `isLoop`：是否环线
- `branchType`：分叉类型，默认 `none`
- `stations`：该线路上的站点节点
- `layoutMode`：编辑器展示方向，默认 `horizontal`

### 2.2 Station

表示某条线路上的一个站点节点。

字段：

- `stationId`：当前线路内站点节点 ID
- `stationGroupId`：物理站点归属组 ID
- `lineId`：所属线路 ID
- `name`：站名
- `aliases`：别名
- `order`：站序
- `latitude`：可选，经度纬度用于定位纠偏
- `longitude`：可选
- `radiusMeters`：站点定位判断半径
- `isTransferStation`：是否换乘站
- `layout`：编辑器位置信息

说明：

- 同一个物理换乘站在不同线路上会有多个 `Station`
- 这些 `Station` 通过同一个 `stationGroupId` 关联

### 2.3 StationGroup

表示一个物理站点。

字段：

- `stationGroupId`
- `displayName`
- `aliases`
- `latitude`
- `longitude`
- `radiusMeters`

用于处理换乘站、同名站、定位纠偏。

### 2.4 TransferRelation

表示两条线路之间的换乘关系。

字段：

- `transferId`
- `fromStationId`
- `toStationId`
- `fromLineId`
- `toLineId`
- `walkingMinutes`
- `samePlatform`
- `notes`

### 2.5 TimetableProfile

表示运行日历类型。

字段：

- `profileId`：如 `workday`、`weekend`、`holiday`
- `name`
- `ruleType`：`weekday` / `weekend` / `holiday` / `special`
- `isDefault`

北京地铁至少需要工作日和节假日/周末两类。后续可加特殊运营日。

### 2.6 TimetableSegment

表示两站之间的计划运行时间。

字段：

- `segmentId`
- `lineId`
- `profileId`
- `fromStationId`
- `toStationId`
- `direction`
- `durationSeconds`

第一版优先用站间耗时，而不是完整车次表。原因是本应用关注提醒递推，不需要展示所有车次。

### 2.7 RoutePreset

表示常用路线方案。

字段：

- `routeId`
- `name`
- `startStationId`
- `transferStationIds`
- `endStationId`
- `createdAt`
- `updatedAt`

常用路线只保存站点组合，不保存提醒方式和提前几站。

实现约定：

- `transferStationIds` 保存用户选择的换乘节点。真实地铁数据里，同一物理换乘站在不同线路上可能对应不同 `stationId`，因此运行前会通过 `TransferRelation` 把一个换乘节点拆成“上一段到达节点”和“下一段出发节点”。
- 多次换乘时，运行计划会为每个换乘点选择一组入站/出站节点，并验证这些节点能串成从始发站到终点站的完整路径。
- 如果两条线临时使用同一个 `stationId` 表示换乘点，运行计划也允许把它当作入站和出站都是同一节点的简化换乘。
- 提醒方式、提前站数、日历类型仍从全局 `ReminderSettings` 读取；常用路线只负责描述站点组合。

### 2.8 ReminderSettings

全局提醒设置。

字段：

- `advanceStationCount`
- `transferAlertMode`：`vibrate` / `sound`
- `destinationAlertMode`：`vibrate` / `sound`
- `enableTransferLocationCorrection`
- `enableDestinationLocationCorrection`
- `calendarMode`：`auto` / `workday` / `weekend` / `holiday` / `special`
- `locationTickSeconds`

默认：

- `advanceStationCount = 1`
- `transferAlertMode = vibrate`
- `destinationAlertMode = sound`
- `enableTransferLocationCorrection = true`
- `enableDestinationLocationCorrection = true`
- `calendarMode = auto`
- `locationTickSeconds = 15`

### 2.9 DirectionOverride

表示用户对歧义路径的手动确认结果。

字段：

- `overrideId`
- `lineId`
- `fromStationId`
- `toStationId`
- `selectedDirection`
- `createdAt`
- `updatedAt`

用于记忆环线、分叉线、同名站等场景下的方向选择。方向推断前如果存在匹配记录，应优先使用该记录。

## 3. JSON 存档结构

JSON 是 UI 编辑器数据的导入导出格式。

根结构：

```json
{
  "schemaVersion": 1,
  "exportedAt": "2026-05-25T00:00:00+08:00",
  "settings": {
    "advanceStationCount": 1,
    "transferAlertMode": "vibrate",
    "destinationAlertMode": "sound",
    "calendarMode": "auto",
    "locationTickSeconds": 15
  },
  "stationGroups": [],
  "lines": [],
  "transferRelations": [],
  "timetableProfiles": [],
  "timetableSegments": [],
  "routePresets": []
}
```

### 3.1 JSON Line 示例

```json
{
  "lineId": "bj-line-1",
  "name": "1号线",
  "color": "#C23A30",
  "isLoop": false,
  "branchType": "none",
  "layoutMode": "horizontal",
  "stations": [
    {
      "stationId": "bj-line-1-pingguoyuan",
      "stationGroupId": "bj-station-pingguoyuan",
      "name": "苹果园",
      "aliases": [],
      "order": 1,
      "latitude": 39.926,
      "longitude": 116.177,
      "radiusMeters": 250,
      "isTransferStation": true,
      "layout": {
        "x": 0,
        "y": 0
      }
    }
  ]
}
```

### 3.2 JSON 导入规则

导入采用覆盖更新。

流程：

1. 解析 JSON
2. 校验 `schemaVersion`
3. 校验 ID 唯一性
4. 校验站点顺序
5. 校验换乘关系是否引用存在的站点
6. 校验时刻表 segment 是否连通
7. 备份当前数据库快照
8. 覆盖写入新数据
9. 失败时回滚

## 4. Room 表建议

建议实体：

- `LineEntity`
- `StationEntity`
- `StationGroupEntity`
- `TransferRelationEntity`
- `TimetableProfileEntity`
- `TimetableSegmentEntity`
- `RoutePresetEntity`
- `RoutePresetTransferEntity`
- `DirectionOverrideEntity`

轻量设置放到 DataStore：

- `ReminderSettings`
- `LastUsedRouteId`
- `ManualCalendarOverride`
- `LastPermissionCheck`

## 5. 方向推断

输入：

- 当前线路
- 当前段起点
- 当前段终点

规则：

1. 找到起点和终点在同一线路中的 `order`
2. 如果 `target.order > start.order`，方向为 `forward`
3. 如果 `target.order < start.order`，方向为 `backward`
4. 如果线路是环线，计算顺时针和逆时针站数，默认选站数更少的方向
5. 如果有分叉且路径不唯一，进入人工确认，并记忆确认结果

如果存在匹配的 `DirectionOverride`，优先使用用户确认过的方向。

## 6. 会话对象

### 6.1 RouteSession

字段：

- `sessionId`
- `routeId`
- `startedAt`
- `calendarProfileId`
- `segments`
- `currentSegmentIndex`
- `state`
- `delayOffsetSeconds`
- `lastLocation`
- `lastCorrectionAt`

### 6.2 RouteSegment

字段：

- `segmentIndex`
- `lineId`
- `direction`
- `fromStationId`
- `toStationId`
- `plannedStations`
- `plannedDurations`
- `targetStationId`
- `targetType`
- `transferAfterSegment`

`RouteSessionPlan` 在运行前由 `RoutePreset`、线路节点、换乘关系、时刻表 profile、站间耗时和全局设置生成。它需要携带：

- `routeId`
- `calendarProfileId`
- `settings`
- `segments`

这样前台服务加载完本地数据后，可以直接把计划交给 `RouteSessionController.loadRouteData()`，不需要 UI 再参与推导。

运行层还会从本地数据派生一份站点定位表：

- `stationId`
- `latitude`
- `longitude`
- `radiusMeters`

这份定位表不进入状态机 reducer，而是供 feature/session 的定位纠偏 adapter 使用，把原始 GPS 样本转换成 `TransferLocationSample`。

## 7. 会话状态机

状态：

- `Idle`
- `Preparing`
- `Running`
- `ApproachingTransfer`
- `TransferWindow`
- `TransferConfirmed`
- `ApproachingDestination`
- `Alerting`
- `Completed`
- `Paused`
- `Error`

### 7.1 状态流

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> Preparing: StartRoute
    Preparing --> Running: DataLoaded
    Running --> ApproachingTransfer: AdvanceStationReached
    Running --> ApproachingDestination: AdvanceStationReached
    ApproachingTransfer --> TransferWindow: ArriveTransferWindow
    TransferWindow --> TransferConfirmed: LocationConfirmed
    TransferWindow --> Running: TimeBasedFallback
    TransferConfirmed --> Running: NextSegmentStarted
    ApproachingDestination --> Alerting: AlertDue
    Alerting --> Completed: DestinationReached
    Running --> Paused: Pause
    Paused --> Running: Resume
    Running --> Error: FatalDataError
    Paused --> Idle: Stop
    Error --> Idle: Reset
```

## 8. 提醒触发规则

### 8.1 提前站数

用户设置 `advanceStationCount`。

当当前预计站点距离目标站点小于等于该值时，进入提醒候选状态。

### 8.2 中转提醒

触发条件满足任意一项：

- 当前段距离中转站小于等于提前站数
- 当前时间进入中转站前预计时间窗口
- 定位接近中转站前一站或中转站

触发后：

- 使用 `transferAlertMode`
- 进入 `ApproachingTransfer`
- 打开换乘定位纠偏窗口

### 8.3 终点提醒

触发条件满足任意一项：

- 当前段距离终点站小于等于提前站数
- 当前时间进入终点前预计时间窗口
- 定位接近终点前一站或终点站附近

触发后：

- 使用 `destinationAlertMode`
- 进入 `ApproachingDestination`
- 如果设置允许，打开终点定位校正窗口

## 9. 定位纠偏

### 9.1 关键窗口

只在这些阶段提高定位频率：

- 接近中转站
- 中转站停留/步行期间
- 换乘完成后短时间
- 接近终点

目标刷新间隔为 `locationTickSeconds`，默认 15 秒。

当前实现：

- `RouteSessionController` 收到换乘提醒 effect 后打开 `TransferWindow`。
- `SessionLocationCorrectionCoordinator` 只在 `TransferWindow`、`ApproachingDestination` 和 `Alerting` 等纠偏窗口内订阅 `LocationClient.locationUpdates()`。
- `SubwayLocationRequest.intervalMillis` 使用 `ReminderSettings.locationTickSeconds`，默认 15 秒。
- 每个定位样本会先尝试匹配当前段内的站点坐标半径；如果命中站点，则向状态机发送带 `observedAtEpochMillis` 的 `StationProgress`，用于更新晚点偏移。
- `SessionLocationCorrectionMapper` 根据原线路换乘节点、下一线路出发节点和下一站的定位半径，把 `LocationSample` 转成 `TransferLocationSample`。
- 如果当前路线没有可用站点坐标，或定位流不可用，则触发 `LocationUnavailable`，状态机回到时刻表兜底。

### 9.2 换乘成功判断

满足以下信号中的多个时判定成功：

- 当前时间已经超过原线路到达中转站时间
- 定位离开原线路中转站半径
- 定位接近新线路中转站或下一站
- 当前时间落在下一段列车合理出发窗口
- 后续定位趋势符合下一段方向

不能用单次定位直接判定。

### 9.3 终点校正

接近终点时，如果定位显示仍明显远离目标站，则延后提醒或重复提醒。

如果定位不可用，则继续使用时刻表和 `delayOffsetSeconds` 推算。

当前实现：

- 终点提醒进入 `ApproachingDestination` 或 `Alerting` 后，定位 coordinator 会启动短窗口采样。
- `SessionLocationCorrectionMapper.isDestinationReached()` 会用当前段 `targetStationId` 的坐标和半径判断是否已经进入终点站范围。
- 命中终点范围后调用 `RouteSessionController.onDestinationReached()`，状态机进入 `Completed`。
- 如果终点坐标缺失，仍保持原有时刻表/手动确认兜底；后续可继续增加“距离终点过远时延后提醒”的策略。

## 10. 晚点递推

`delayOffsetSeconds` 表示当前实际进度相对计划时间的偏移。

计算方式：

1. 通过定位或人工确认获得实际站点
2. 找到该站点计划到达时间
3. `delayOffsetSeconds = actualTime - plannedTime`
4. 后续站点预计时间 = 计划时间 + `delayOffsetSeconds`

如果后续再次获得有效定位，则重新计算偏移。

当前实现：

- `StationProgress` 支持可选 `observedAtEpochMillis`。
- 状态机在 `Running`、换乘窗口和终点提醒窗口内收到实际到站时间后，会按当前段站间计划耗时计算该站点的计划到达时间，并更新 `delayOffsetSeconds`。
- 后续 `TimeTick` 会使用 `delayOffsetSeconds` 调整提醒窗口，避免列车晚点或提前时仍按旧时刻表提醒。

## 11. 错误和兜底

必须处理：

- JSON 数据不完整
- 站点不连通
- 换乘关系缺失
- 环线方向歧义
- 分叉线路径歧义
- 无定位权限
- 定位长时间不可用

兜底：

- 数据错误阻止开始会话
- 权限缺失时提示用户打开权限
- 定位不可用时退回时刻表递推
- 方向歧义时请求用户确认并记忆

## 12. 测试规格

优先单元测试：

- JSON 导入导出往返
- 方向推断
- 日历 profile 选择
- 站间耗时递推
- `delayOffsetSeconds` 更新
- 中转提醒触发
- 终点提醒触发
- 换乘成功综合判断

UI 测试：

- 线路切换
- 节点新增/删除/排序
- 站点搜索
- 常用路线选择

## 13. 第一版实现边界

第一版允许：

- 先用站间耗时模型，不做完整列车班次表
- 先做单次换乘，数据模型保留多次换乘能力
- 定位纠偏先用站点半径判断，后续再优化成轨迹趋势

第一版不做：

- 云端同步
- 自动抓取时刻表
- 上架审核适配
- 复杂历史版本管理
