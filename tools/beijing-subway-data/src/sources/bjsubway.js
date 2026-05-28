import { extractRows, extractTables, normalizeStationName, tableTitle } from "../html.js";
import { normalizeTrainTime } from "../time.js";

export function parseBjsubwayFirstLast(html) {
  const records = new Map();
  for (const table of extractTables(html)) {
    const title = tableTitle(table);
    if (!title.includes("首末车时刻表")) continue;
    const lineName = title.replace("首末车时刻表", "").trim();
    const rows = extractRows(table);
    const directionHeaders = rows[1]?.slice(1) || [];
    const dataRows = rows.filter((cells) => cells.length > 3 && !isHeaderCell(cells[0].text));
    const stations = [];
    const windows = [];

    for (const cells of dataRows) {
      if (!cells.slice(1).some((cell) => normalizeTrainTime(cell.text))) continue;
      const stationName = normalizeStationName(cells[0].text);
      if (!stationName) continue;
      stations.push(stationName);
      let cursor = 1;
      directionHeaders.forEach((header, index) => {
        const group = cells.slice(cursor, cursor + header.colspan).map((cell) => cell.text);
        cursor += header.colspan;
        const direction = index === 0 ? "forward" : "backward";
        const terminalName = normalizeDirectionTerminal(header.text) || (index === 0 ? stations.at(-1) : stations[0]);
        const firstTrain = normalizeTrainTime(group[0]);
        const lastTrain = group.slice(1).map(normalizeTrainTime).find(Boolean) || null;
        if (firstTrain || lastTrain) {
          windows.push({
            stationName,
            direction,
            terminalName: normalizeStationName(terminalName || ""),
            serviceKind: "full",
            firstTrain,
            lastTrain,
          });
        }
      });
    }

    records.set(lineName, { lineName, stations: unique(stations), windows });
  }
  return records;
}

export function parseBjsubwayDistances(html) {
  const records = new Map();
  for (const table of extractTables(html)) {
    const title = tableTitle(table);
    if (!title.includes("站间距信息")) continue;
    const lineName = normalizeDistanceLineName(title);
    const distances = [];
    for (const row of extractRows(table)) {
      if (row.length < 3 || row[0].text.includes("起始站名")) continue;
      const fromStationName = normalizeStationName(row[0].text);
      const toStationName = normalizeStationName(row[1].text);
      const distanceMeters = Number(row[2].text.replace(/[^\d]/g, ""));
      if (fromStationName && toStationName && Number.isFinite(distanceMeters) && distanceMeters > 0) {
        distances.push({ fromStationName, toStationName, distanceMeters });
      }
    }
    records.set(lineName, distances);
  }
  return records;
}

function normalizeDirectionTerminal(value) {
  return value
    .replace(/^往/, "")
    .replace(/方向$/, "")
    .trim();
}

function isHeaderCell(value) {
  const compactValue = value.replace(/\s+/g, "");
  return ["车站名称", "首车时间", "末车时间", "全程", "半程"].some((header) => compactValue.includes(header));
}

function normalizeDistanceLineName(value) {
  return value
    .replace("路网车站站间距信息", "")
    .replace("1号线/八通线", "1号线八通线")
    .trim();
}

function unique(values) {
  return [...new Set(values)];
}
