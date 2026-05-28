# 北京地铁官方默认数据设计

日期：2026-05-28

## 1. 背景

用户不应该手动配置北京地铁全网线路、站点和时刻表。应用需要预置一套可导入、可更新、可追溯来源的北京地铁数据包，并允许用户之后用 JSON 覆盖更新。

当前应用的运行引擎依赖 `timetableSegments`，即“同一线路、同一日历 profile、相邻站之间的运行耗时”。这能支撑提前几站提醒、晚点偏移递推和换乘纠偏，但不足以完整表达北京地铁公开时刻表里的这些特点：

- 各站首班车、末班车时间
- 同一方向可能存在多个终点，例如全程车、半程车、小交路
- 工作日、周末、节假日或特殊天气/活动可能采用不同运营组织
- 不同线路由不同运营方维护公开数据

因此，这次不只做“抓一份 JSON”，而是做一个可维护的数据体系。

## 2. 官方数据源

优先使用官方来源，不把第三方聚合站作为主数据源。

### 北京地铁官网

- 首末车时间：https://www.bjsubway.com/station/smcsj/
- 站间距信息：https://www.bjsubway.com/station/zjgls/
- 列车时刻表入口：https://www.bjsubway.com/station/fwss/linefs/

北京地铁官网页面使用 GB2312/GBK 风格编码，采集器需要按 `gb18030` 解码。部分页面会对普通脚本请求返回 403，因此采集器要记录失败原因，并允许使用已保存的 HTML 快照继续生成数据。

### 京港地铁官网

- 4号线-大兴线：https://www.mtr.bj.cn/service/line/timetable/line-4
- 14号线：https://www.mtr.bj.cn/service/line/timetable/line-14
- 16号线：https://www.mtr.bj.cn/service/line/timetable/line-16
- 17号线：https://www.mtr.bj.cn/service/line/timetable/line-17

京港地铁页面是 Nuxt SSR 页面，`window.__NUXT__` 中包含线路元数据和时刻表 HTML。采集器可以解析其中的 `line`、`lines`、`timetable.content`，再从表格里提取站点、首班车、末班车和方向信息。

### 北京市轨道交通运营管理有限公司官网

- 首末车时间：https://www.bjmoa.cn/stationList_346.html

该来源覆盖燕房线、大兴机场线、19号线等不在北京地铁官网首末车总表里的线路。

### 线路来源覆盖

第一阶段按以下来源分组采集；缺失线路必须出现在生成报告中，不能静默跳过。

| 来源 | 线路 |
| --- | --- |
| 北京地铁官网首末车/站间距 | 1号线八通线、2号线、3号线、5号线、6号线、7号线、8号线、9号线、10号线、11号线、12号线、13号线、15号线、18号线、房山线、昌平线、亦庄线、S1线、首都机场线 |
| 京港地铁官网 | 4号线-大兴线、14号线、16号线、17号线 |
| 北京市轨道交通运营管理有限公司官网 | 燕房线、大兴机场线、19号线 |
| 待单独确认官方来源 | 西郊线、亦庄T1线 |

## 3. 推荐数据模型

### 3.1 保留现有运行模型

继续保留：

- `timetableProfiles`
- `timetableSegments`

它们仍然是提醒引擎的直接输入。生成器根据官方站点顺序和官方时刻表推导每对相邻站耗时：

- 优先使用同方向连续站点的首班车时间差
- 如果首班车时间缺失，使用末班车时间差
- 如果首末车都缺失，使用站间距和保守速度估算，并在生成报告中标记
- 对反向方向独立计算，不强行假设和正向相等

### 3.2 新增服务窗口模型

为了保存北京地铁公开时刻表的真实语义，建议将 archive 升级到 `schemaVersion = 3`，新增：

```json
{
  "serviceWindows": [
    {
      "windowId": "bjsubway-line-1-batong-weekday-forward-pingguoyuan-001",
      "lineId": "bjsubway-line-1-batong",
      "profileId": "weekday",
      "direction": "forward",
      "stationId": "bjsubway-line-1-batong-pingguoyuan",
      "terminalStationId": "bjsubway-line-1-batong-universal-resort",
      "serviceKind": "full",
      "firstTrain": "05:09",
      "lastTrain": "22:47",
      "sourceId": "bjsubway-smcsj-2026-05-28"
    }
  ]
}
```

字段含义：

- `windowId`：稳定主键
- `lineId`：线路编号
- `profileId`：日历类型，例如 `weekday`、`weekend_holiday`
- `direction`：`forward` 或 `backward`
- `stationId`：该站在线路上的节点编号
- `terminalStationId`：该班车终点；支持全程、半程、小交路
- `serviceKind`：`full`、`short_turn`、`temporary`、`unknown`
- `firstTrain`：首班车时间，可为空
- `lastTrain`：末班车时间，可为空
- `sourceId`：来源记录编号

第一阶段就要把 `serviceWindows` 和 `dataSources` 写入 archive，并将 schema 升到 `schemaVersion = 3`。当前提醒引擎可以暂时不直接使用 `serviceWindows`，但 UI 和未来运行引擎可以用它判断“当前时间是否仍有车”“末班半程是否不能到达目标站”。

### 3.3 新增来源记录

建议新增：

```json
{
  "dataSources": [
    {
      "sourceId": "bjsubway-smcsj-2026-05-28",
      "operator": "北京地铁",
      "url": "https://www.bjsubway.com/station/smcsj/",
      "fetchedAt": "2026-05-28T00:00:00+08:00",
      "contentHash": "sha256:...",
      "notes": "首末车时间页面"
    }
  ]
}
```

这能解决后续维护问题：用户看到数据异常时，我们知道来源、抓取时间和具体生成版本。

### 3.4 日历 profile

默认数据包至少生成：

- `weekday`：工作日
- `weekend_holiday`：周末/节假日

如果某个官方页面没有区分工作日和节假日，则两个 profile 先复用同一组 `timetableSegments`，并在生成报告中记录“来源未区分”。这样不会阻塞应用可用性，也不会伪造不存在的精细差异。

### 3.5 稳定 ID 规则

生成器不能依赖页面里的临时 DOM id。稳定 ID 规则如下：

- `lineId`：用来源方线路别名优先，例如 `bjsubway-line-1-batong`、`mtr-line-4-daxing`。
- `stationGroupId`：基于标准站名生成 `station-group-<hash>`；同名换乘站共享同一个 group。
- `stationId`：`<lineId>-<stationNameHash>`；如果同一线路出现同名站，再追加站序。
- `segmentId`：`<lineId>-<profileId>-<direction>-<fromHash>-<toHash>`。
- `windowId`：`<lineId>-<profileId>-<direction>-<stationHash>-<terminalHash>-<serviceKind>`。

站名标准化只做必要处理：去首尾空白、统一全角/半角括号、删除换乘脚注和星号，不做激进简称替换。

### 3.6 相邻站耗时推导规则

对每条线路、每个 profile、每个方向，按线路站序生成相邻站耗时。

1. 从同一方向、同一终点、同一 serviceKind 的连续站点时间中生成候选时间差。
2. 时间格式支持 `HH:mm` 和 `次日H:mm`，统一转换为运营日内分钟。
3. 候选时间差必须在 45 秒到 1200 秒之间，否则视为无效。
4. 如果同一相邻站有多个有效候选值，取中位数，并四舍五入到 15 秒。
5. 如果没有有效候选值，但存在站间距，则按站间距估算：
   - 普通地铁：`distanceMeters / 9.72 + 30` 秒，9.72 m/s 约等于 35 km/h。
   - 机场快线/大兴机场线：`distanceMeters / 19.44 + 30` 秒，19.44 m/s 约等于 70 km/h。
   - 估算值限制在 75 秒到 1200 秒之间，并四舍五入到 15 秒。
6. 如果既没有有效时间差也没有站间距，使用 150 秒兜底，并在报告中列为手动兜底区间。

每个 segment 必须保存来源类型：

- `timeDelta`：由相邻站首末车时间差推导。
- `distanceEstimate`：由官方站间距估算。
- `manualFallback`：生成器兜底值，需要人工关注。
- `userCalibration`：用户在 UI 或 JSON 中校准。
- `unknown`：旧数据或外部导入未声明来源。

用户校准不改变运行引擎：运行时仍然读取当前 `durationSeconds` 累加 ETA，来源字段用于编辑展示、导入导出、报告和后续官方数据更新合并。

## 4. 采集和生成流程

新增一个离线生成工具，不在 App 运行时抓网页。

流程：

1. 下载官方页面 HTML，并保存 raw snapshot。
2. 按来源解析线路、站点顺序、首末车表、站间距表。
3. 归一化线路名、站名、方向、终点、小交路标签。
4. 生成 `stationGroups`、`lines`、`timetableProfiles`、`timetableSegments`、`serviceWindows`、`dataSources`。
5. 运行 archive validator。
6. 输出：
   - `app/src/main/assets/default_subway_archive.json`
   - `tools/beijing-subway-data/build/report.md`
   - `tools/beijing-subway-data/build/source-manifest.json`

生成工具可以放在 `tools/beijing-subway-data/`，优先使用 Node.js，原因是：

- 项目开发环境已经有 Node
- 解析 HTML 和生成 JSON 更轻量
- 不影响 Android 运行时代码体积
- 可以在 Gradle 之外单独运行和复核

## 5. 应用预置导入策略

首次启动时，如果本地数据库为空，则自动导入 `default_subway_archive.json`。

规则：

- 只在本地没有线路数据时自动导入
- 用户手动导入 JSON 时仍是覆盖更新
- 已有用户数据时不自动覆盖
- 设置页后续可以增加“恢复官方默认数据”
- 自动导入失败时在设置页显示中文错误，并允许用户手动重试

需要在 `SubwayArchiveRepository` 或新的 `DefaultArchiveInstaller` 中实现：

- `installIfEmpty()`
- `restoreDefaultArchive()`
- `defaultArchiveVersion` 或 `contentHash` 记录

## 6. 校验规则

新增校验：

- `serviceWindows` 引用的 `lineId`、`profileId`、`stationId`、`terminalStationId` 必须存在
- 同一 `windowId` 不允许重复
- `firstTrain`、`lastTrain` 格式必须是 `HH:mm` 或 `次日H:mm`
- `direction` 必须合法
- `serviceKind` 必须合法
- `timetableSegments` 对每条线路、每个 profile、每个方向必须覆盖连续相邻站
- 推导出的相邻站耗时必须大于 0，且异常过大时生成警告

导入错误继续使用中文字段语义，避免直接暴露内部字段名。

## 7. 分阶段实现

### 第一阶段：可用默认数据包

目标是让应用第一次安装后就有北京地铁线路、站点和基础运行耗时。

范围：

- archive schema 升级到 v3
- 新增 `serviceWindows` 和 `dataSources`，但运行引擎暂不消费
- 官方首末车/站间距采集
- 生成 `timetableSegments`
- 预置 archive 自动导入
- 文档和生成报告

不强求完整每班车时刻。

验收标准：

- `default_subway_archive.json` 能被 `SubwayBellJsonCodec` 解码。
- `SubwayBellJsonValidator` 对默认数据返回空错误列表。
- 采集覆盖表里的已确认官方来源线路都有站点和相邻站段。
- 每个 `timetableSegment.durationSeconds > 0`。
- 生成报告列出抓取来源、内容 hash、线路覆盖、估算段、需要人工复核的段。
- 应用首次启动时，本地数据库为空会自动导入默认数据；已有用户数据不会被覆盖。

### 第二阶段：服务窗口参与运行判断

目标是让运行引擎知道全程/半程/小交路限制。

范围：

- `serviceWindows` UI 展示
- 运行前判断当前时间是否有车
- 末班车与半程车目标可达性提示

### 第三阶段：完整列车级时刻表

如果官方页面能稳定提供各站每班车到发时刻，再新增 `stationDepartures` 或等价模型。

范围：

- 工作日/节假日完整车次
- 更精确的晚点纠偏
- 下一班车级别提醒

## 8. 风险和处理

- 官方页面结构可能变化：采集器必须有快照、报告和失败提示。
- 图片版完整时刻表暂不做 OCR：预置基础数据由可解析来源生成，用户通过 UI 或 JSON 校准常用区间。
- 部分线路由不同运营方维护：每条线路记录 `sourceId`，不要混用来源。
- 公开数据可能只有首末车：第一阶段只承诺基础运行耗时和服务窗口，不假装有完整车次。
- 分叉线、环线、小交路复杂：先完整保存事实数据，再让运行引擎逐步消费。
- 节假日特殊运营会临时调整：默认数据只能作为基础数据，设置页保留手动覆盖和 JSON 覆盖。

## 9. 结论

采用“官方采集器 + schema v3 + 默认 archive 预置导入”的方案。

这个方案比手工配置可靠，也比一次性粘贴 JSON 更可维护。当前提醒引擎继续使用相邻站耗时，新增服务窗口保存北京地铁首末班、小交路和多日历类型信息，为后续更精确的运行判断留出结构空间。
