# 北京地铁数据维护说明

## 目标

应用运行时不抓取网页，只读取内置的 `app/src/main/assets/default_subway_archive.json`。这样可以保证通勤提醒在地铁弱网环境下仍能工作，也不会因为持续联网、导航或后台定位而明显增加耗电。

官方数据采集放在开发阶段执行，工具位于 `tools/beijing-subway-data/`。生成结果会保留来源记录、内容哈希和抓取时间，便于后续核对。

## 官方来源

当前生成器使用以下官方页面：

- 北京地铁首末车时间：`https://www.bjsubway.com/station/smcsj/`
- 北京地铁站间距：`https://www.bjsubway.com/station/zjgls/`
- 北京京港地铁线路时刻表：`https://www.mtr.bj.cn/service/line/timetable/line-4`、`line-14`、`line-16`、`line-17`
- 北京市轨道交通运营管理有限公司首末车时间：`https://www.bjmoa.cn/stationList_346.html?sline=24`、`sline=26`、`sline=16`
- 北京市轨道交通运营管理有限公司站间距：`https://www.bjmoa.cn/metroLineList.html?sline=24`、`sline=26`、`sline=16`

`line-sources.json` 是覆盖范围表。新增或调整线路时，先改这个配置，再补解析器或映射规则。

图片版完整列车时刻表暂不做 OCR。原因是图片识别需要额外人工校验，容易把颜色标记、小交路和低清晰度字符误判。当前产品策略是：系统预置一套可复现生成的基础数据，用户只在图形界面或 JSON 中校准自己常用区间。

## 更新流程

在仓库根目录执行：

```bash
node --test tools/beijing-subway-data/test/*.test.mjs
node tools/beijing-subway-data/src/generate-default-archive.mjs
gradle :app:testDebugUnitTest --tests com.subwaybell.app.DefaultArchiveAssetTest
```

生成器会写入：

- `app/src/main/assets/default_subway_archive.json`
- `tools/beijing-subway-data/build/source-manifest.json`
- `tools/beijing-subway-data/build/report.md`

如果官方页面临时访问失败，生成器会尝试使用 `tools/beijing-subway-data/build/snapshots/` 下最近一次成功抓取的快照，并在 manifest 中标记 `fromSnapshot = true`。快照只作为开发兜底，不需要提交。

## 数据模型口径

归档格式使用 schema v3：

- `dataSources` 保存官方来源、抓取时间、内容哈希和备注。
- `serviceWindows` 保存站点级首末车窗口，适合后续做运营时间判断和更精细的校正。
- `timetableSegments` 保存相邻站耗时，是当前提醒引擎直接使用的数据。

区间耗时优先级：

1. 同方向、同终点、同服务类型的相邻站首末车时间差。
2. 官方站间距加线路速度估算。
3. 150 秒兜底，并在 `build/report.md` 的“手动兜底区间”中列出。

每个 `timetableSegment` 会保存来源：

- `timeDelta`：由相邻站首末车时间差推导。
- `distanceEstimate`：由官方站间距估算。
- `manualFallback`：生成器兜底值，需要后续人工关注。
- `userCalibration`：用户校准值，优先作为运行时 ETA 输入。
- `unknown`：旧数据或外部导入未声明来源。

用户在时刻表编辑界面修改区间耗时后，该区间会标记为用户校准。提醒会话不区分来源分支，始终读取当前数据库中的 `durationSeconds` 累加 ETA；定位只在换乘站、换乘后一站、终点前等关键点做校正。

图形界面按站点名称展示和编辑这些区间耗时：站点组 ID、站点 ID、区间 ID 只作为内部关联字段保留，不出现在普通配置表单中。用户校准时选择的是起点站名、终点站名和运行耗时，保存时再映射回 `fromStationId` / `toStationId`。

站点详情页是当前推荐的人工校准入口之一。用户在线路编辑页点击线性节点后，进入单站详情，直接查看和修改该站相邻区间的耗时；保存后来源标记为 `userCalibration`，提醒会话后续按校准后的 `durationSeconds` 计算 ETA。

## 工作日和节假日

应用内置两个日历档案：`工作日` 和 `周末/节假日`。当前已接入的官方页面没有稳定提供可机器化区分的两套相邻站运行时长，所以生成器会为两个档案复用同一组数据，并在报告备注中说明。

如果后续接入官方完整列车时刻表页面，建议保留 `serviceWindows`，新增或扩展可表达发车计划的结构，再由生成器分别推导工作日和节假日的 `timetableSegments`。

## 覆盖范围

当前预置数据覆盖 26 条线路，共 519 个线路站点记录。`西郊线` 和 `亦庄T1线` 暂时标记为“待确认稳定官方数据源”，不要在文档或发布说明中声明完整覆盖这两条线路。

每次更新后先查看 `tools/beijing-subway-data/build/report.md`：

- 确认“未覆盖或需确认”没有新增已确认线路。
- 确认“手动兜底区间”数量没有异常增加。
- 确认 manifest 中没有意外使用快照。

## 官方页面结构变化

如果解析失败，优先处理顺序：

1. 保存当前官方页面快照，用最小 fixture 复现解析问题。
2. 先补 `tools/beijing-subway-data/test/fixtures/` 和 `parser.test.mjs`。
3. 再修改 `src/sources/` 下对应解析器。
4. 重新生成资产并运行应用侧资产校验。

不要在 Android 运行时临时抓网页。运行时只导入已经验证过的 JSON。

## 手动 JSON

用户仍然可以通过应用内的 JSON 导入覆盖当前数据。当前策略是覆盖更新，不做版本并存。导入后再次启动应用不会自动覆盖用户数据；只有数据库为空时，首次启动安装器才会导入内置默认数据。
