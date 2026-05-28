import path from "node:path";
import { fileURLToPath } from "node:url";
import { parseBjmoaDistances, parseBjmoaFirstLast } from "./sources/bjmoa.js";
import { parseBjsubwayDistances, parseBjsubwayFirstLast } from "./sources/bjsubway.js";
import { parseMtrLinePage } from "./sources/mtr.js";
import { deriveSegments } from "./derive-segments.js";
import { normalizeStationName } from "./html.js";
import { stationGroupId, stationId, serviceWindowId, stableHash } from "./id.js";
import { fetchText, readJson, writeJson, writeText } from "./io.js";
import { validateArchive } from "./archive-validator.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const toolRoot = path.resolve(__dirname, "..");
const repoRoot = path.resolve(toolRoot, "..", "..");
const configPath = path.join(toolRoot, "config", "line-sources.json");
const buildDir = path.join(toolRoot, "build");
const snapshotsDir = path.join(buildDir, "snapshots");
const archivePath = path.join(repoRoot, "app", "src", "main", "assets", "default_subway_archive.json");

const config = await readJson(configPath);
const generation = await collectLineData(config);
const archive = buildArchive(config, generation.lines, generation.dataSources, generation.segmentReport);
const archiveErrors = validateArchive(archive);
if (archiveErrors.length > 0) {
  throw new Error(`生成的 archive 未通过校验:\n${archiveErrors.join("\n")}`);
}

await writeJson(archivePath, archive);
await writeJson(path.join(buildDir, "source-manifest.json"), generation.manifest);
await writeText(path.join(buildDir, "report.md"), buildReport(config, generation, archive));

console.log(`已生成 ${archivePath}`);
console.log(`线路数: ${archive.lines.length}, 站点数: ${archive.lines.flatMap((line) => line.stations).length}`);

async function collectLineData(config) {
  const dataSources = [];
  const manifest = [];
  const missingLines = [];
  const sourceNotes = [];
  const lines = [];

  const bjsubwaySource = config.sources.find((source) => source.sourceKey === "bjsubway");
  const bjFirstLast = await fetchOfficialPage(bjsubwaySource.firstLastUrl, "mixed", "bjsubway-smcsj.html", dataSources, manifest, bjsubwaySource.operator, "北京地铁首末车时间");
  const bjDistance = await fetchOfficialPage(bjsubwaySource.distanceUrl, "mixed", "bjsubway-zjgls.html", dataSources, manifest, bjsubwaySource.operator, "北京地铁站间距");
  const bjFirstLastRecords = parseBjsubwayFirstLast(bjFirstLast.text);
  const bjDistanceRecords = parseBjsubwayDistances(bjDistance.text);

  for (const lineConfig of config.lines.filter((line) => line.sourceKey === "bjsubway")) {
    const firstLast = bjFirstLastRecords.get(lineConfig.sourceLineName);
    if (!firstLast) {
      missingLines.push({ lineName: lineConfig.name, reason: "北京地铁首末车表未找到对应线路" });
      continue;
    }
    lines.push({
      ...lineConfig,
      sourceId: bjFirstLast.sourceId,
      distanceSourceId: bjDistance.sourceId,
      stations: firstLast.stations,
      windows: firstLast.windows,
      distances: bjDistanceRecords.get(lineConfig.sourceLineName) || [],
      sourceDifferentiatesCalendar: false,
    });
  }

  const mtrSource = config.sources.find((source) => source.sourceKey === "mtr");
  for (const lineConfig of config.lines.filter((line) => line.sourceKey === "mtr")) {
    const url = `${mtrSource.baseUrl}/${lineConfig.path}`;
    const fetched = await fetchOfficialPage(url, "utf-8", `mtr-${lineConfig.path}.html`, dataSources, manifest, mtrSource.operator, `${lineConfig.name}首末车时间`);
    const parsed = parseMtrLinePage(fetched.text);
    lines.push({
      ...lineConfig,
      color: lineConfig.color || parsed.color,
      sourceId: fetched.sourceId,
      stations: parsed.stations,
      windows: parsed.windows,
      distances: [],
      sourceDifferentiatesCalendar: false,
    });
  }

  const bjmoaSource = config.sources.find((source) => source.sourceKey === "bjmoa");
  for (const lineConfig of config.lines.filter((line) => line.sourceKey === "bjmoa")) {
    const firstLastUrl = `${bjmoaSource.firstLastUrl}?sline=${lineConfig.sline}`;
    const distanceUrl = `${bjmoaSource.distanceUrl}?sline=${lineConfig.sline}`;
    const firstLast = await fetchOfficialPage(firstLastUrl, "utf-8", `bjmoa-station-${lineConfig.sline}.html`, dataSources, manifest, bjmoaSource.operator, `${lineConfig.name}首末车时间`);
    const distance = await fetchOfficialPage(distanceUrl, "utf-8", `bjmoa-distance-${lineConfig.sline}.html`, dataSources, manifest, bjmoaSource.operator, `${lineConfig.name}站间距`);
    const parsed = parseBjmoaFirstLast(firstLast.text);
    const distances = parseBjmoaDistances(distance.text);
    if (parsed.stations.length === 0) {
      missingLines.push({ lineName: lineConfig.name, reason: "北京轨道运营首末车表未解析到站点" });
      continue;
    }
    lines.push({
      ...lineConfig,
      color: lineConfig.color || parsed.color,
      sourceId: firstLast.sourceId,
      distanceSourceId: distance.sourceId,
      stations: parsed.stations,
      windows: parsed.windows,
      distances,
      sourceDifferentiatesCalendar: false,
    });
  }

  sourceNotes.push("当前官方来源未区分工作日/周末节假日，本次生成将两个日历类型复用同一组时刻数据。");

  return {
    lines,
    dataSources,
    manifest,
    missingLines,
    sourceNotes,
    segmentReport: [],
  };
}

async function fetchOfficialPage(url, encoding, snapshotFileName, dataSources, manifest, operator, notes) {
  const snapshotPath = path.join(snapshotsDir, snapshotFileName);
  const fetched = await fetchText(url, { encoding, snapshotPath });
  const sourceId = `${stableHash(`${operator}|${url}`, 8)}-${fetched.hash.slice(7, 15)}`;
  const sourceRecord = {
    sourceId,
    operator,
    url,
    fetchedAt: fetched.fetchedAt,
    contentHash: fetched.hash,
    notes,
  };
  dataSources.push(sourceRecord);
  manifest.push({ ...sourceRecord, snapshotPath: path.relative(toolRoot, snapshotPath), fromSnapshot: fetched.fromSnapshot, error: fetched.error || null });
  return { ...fetched, sourceId };
}

function buildArchive(config, parsedLines, dataSources, segmentReport) {
  const stationNameCounts = new Map();
  for (const line of parsedLines) {
    for (const stationName of line.stations) {
      const normalized = normalizeStationName(stationName);
      stationNameCounts.set(normalized, (stationNameCounts.get(normalized) || 0) + 1);
    }
  }

  const stationGroups = [...stationNameCounts.keys()]
    .sort((a, b) => a.localeCompare(b, "zh-Hans-CN"))
    .map((stationName) => ({
      stationGroupId: stationGroupId(stationName),
      displayName: stationName,
      aliases: [],
      latitude: null,
      longitude: null,
      radiusMeters: 250,
    }));

  const lines = [];
  const serviceWindows = [];
  const timetableSegments = [];

  for (const line of parsedLines) {
    const stationIdsByName = new Map();
    const stations = line.stations.map((stationName, index) => {
      const normalized = normalizeStationName(stationName);
      const id = stationId(line.lineId, normalized, index + 1);
      stationIdsByName.set(normalized, id);
      return {
        stationId: id,
        stationGroupId: stationGroupId(normalized),
        name: normalized,
        aliases: [],
        order: index + 1,
        latitude: null,
        longitude: null,
        radiusMeters: 250,
        isTransferStation: (stationNameCounts.get(normalized) || 0) > 1,
        layout: { x: index, y: 0 },
      };
    });

    lines.push({
      lineId: line.lineId,
      name: line.name,
      color: line.color,
      isLoop: false,
      branchType: "none",
      layoutMode: line.layoutMode || "horizontal",
      stations,
    });

    for (const profile of config.profiles) {
      for (const window of line.windows) {
        const stationName = normalizeStationName(window.stationName);
        const terminalName = stationIdsByName.has(normalizeStationName(window.terminalName))
          ? normalizeStationName(window.terminalName)
          : (window.direction === "forward" ? line.stations.at(-1) : line.stations[0]);
        const station = stationIdsByName.get(stationName);
        const terminal = stationIdsByName.get(normalizeStationName(terminalName));
        if (!station || !terminal) continue;
        serviceWindows.push({
          windowId: serviceWindowId(
            line.lineId,
            profile.profileId,
            window.direction,
            stationName,
            terminalName,
            window.serviceKind,
            `${window.firstTrain || ""}|${window.lastTrain || ""}`,
          ),
          lineId: line.lineId,
          profileId: profile.profileId,
          direction: window.direction,
          stationId: station,
          terminalStationId: terminal,
          serviceKind: window.serviceKind,
          firstTrain: window.firstTrain,
          lastTrain: window.lastTrain,
          sourceId: line.sourceId,
        });
      }

      for (const direction of ["forward", "backward"]) {
        const derived = deriveSegments({
          lineId: line.lineId,
          profileId: profile.profileId,
          direction,
          stations: line.stations.map(normalizeStationName),
          stationIdsByName,
          windows: line.windows.map((window) => ({ ...window, stationName: normalizeStationName(window.stationName) })),
          distances: line.distances || [],
          speedType: line.speedType || "normal",
        });
        timetableSegments.push(...derived.segments);
        segmentReport.push(...derived.report);
      }
    }
  }

  return {
    schemaVersion: 3,
    exportedAt: new Date().toISOString(),
    settings: {
      advanceStationCount: 1,
      transferAlertMode: "vibrate",
      destinationAlertMode: "sound",
      calendarMode: "auto",
      locationTickSeconds: 15,
      enableTransferLocationCorrection: true,
      enableDestinationLocationCorrection: true,
    },
    stationGroups,
    lines,
    transferRelations: [],
    timetableProfiles: config.profiles,
    timetableSegments,
    directionOverrides: [],
    dataSources,
    serviceWindows,
    routePresets: [],
  };
}

function buildReport(config, generation, archive) {
  const segmentCounts = generation.segmentReport.reduce((acc, item) => {
    acc[item.sourceType] = (acc[item.sourceType] || 0) + 1;
    return acc;
  }, {});
  const manualFallbackSegments = generation.segmentReport.filter((item) => item.sourceType === "manualFallback");
  const lines = [
    "# 北京地铁默认数据生成报告",
    "",
    `生成时间: ${archive.exportedAt}`,
    "",
    "## 数据来源",
    ...generation.manifest.map((source) => `- ${source.operator}: ${source.url} (${source.contentHash}${source.fromSnapshot ? ", 使用快照" : ""})`),
    "",
    "## 线路覆盖",
    ...archive.lines.map((line) => `- ${line.name}: ${line.stations.length} 站, ${archive.timetableSegments.filter((segment) => segment.lineId === line.lineId).length} 区间`),
    "",
    "## 未覆盖或需确认",
    ...generation.missingLines.map((line) => `- ${line.lineName}: ${line.reason}`),
    ...config.unconfirmedOfficialSources.map((lineName) => `- ${lineName}: 待确认稳定官方数据源`),
    "",
    "## 区间耗时来源",
    `- timeDelta: ${segmentCounts.timeDelta || 0}`,
    `- distanceEstimate: ${segmentCounts.distanceEstimate || 0}`,
    `- manualFallback: ${segmentCounts.manualFallback || 0}`,
    "",
    "## 手动兜底区间",
    ...(manualFallbackSegments.length === 0
      ? ["- 无"]
      : manualFallbackSegments.map((segment) => {
          const line = archive.lines.find((item) => item.lineId === segment.lineId);
          const profile = archive.timetableProfiles.find((item) => item.profileId === segment.profileId);
          const directionText = segment.direction === "forward" ? "正向" : "反向";
          return `- ${line?.name || segment.lineId} / ${profile?.name || segment.profileId} / ${directionText}: ${segment.fromStationName} -> ${segment.toStationName}, ${segment.durationSeconds} 秒`;
        })),
    "",
    "## 备注",
    ...generation.sourceNotes.map((note) => `- ${note}`),
    "",
  ];
  return `${lines.join("\n").trimEnd()}\n`;
}
