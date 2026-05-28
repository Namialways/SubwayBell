import vm from "node:vm";
import { extractRows, extractTables, normalizeStationName } from "../html.js";
import { normalizeTrainTime } from "../time.js";

export function parseMtrLinePage(html) {
  const data = extractNuxtData(html);
  const line = data.data[0].line;
  const content = data.data[0].timetable.content;
  const tables = extractTables(content);
  const windows = [];
  const stationOrders = [];

  tables.forEach((table, tableIndex) => {
    const rows = extractRows(table);
    const header = rows[0]?.[0]?.text || "";
    const direction = tableIndex === 0 || header.includes("上行") ? "forward" : "backward";
    const dataRows = rows.filter((cells) => cells.length >= 3 && !isHeaderCell(cells[0].text));
    const tableStations = [];
    for (const cells of dataRows) {
      const stationName = normalizeStationName(cells[0].text);
      if (!stationName) continue;
      tableStations.push(stationName);
      const firstTrain = normalizeTrainTime(cells[1].text);
      const lastTrain = normalizeTrainTime(cells[2].text);
      if (firstTrain || lastTrain) {
        windows.push({
          stationName,
          direction,
          terminalName: "",
          serviceKind: "full",
          firstTrain,
          lastTrain,
        });
      }
    }
    if (tableIndex === 0) stationOrders.push(...tableStations);
  });

  const stations = stationOrders.length > 0 ? stationOrders : unique(windows.map((window) => window.stationName));
  for (const window of windows) {
    if (!window.terminalName) {
      window.terminalName = window.direction === "forward" ? stations.at(-1) : stations[0];
    }
  }

  return {
    lineName: line.name,
    color: line.color,
    stations: unique(stations),
    windows,
    distances: [],
  };
}

function extractNuxtData(html) {
  const match = html.match(/<script>window\.__NUXT__=([\s\S]*?)<\/script>/);
  if (!match) throw new Error("MTR Nuxt payload not found");
  const context = { result: undefined };
  vm.createContext(context);
  vm.runInContext(`result = ${match[1]}`, context, { timeout: 1000 });
  return context.result;
}

function unique(values) {
  return [...new Set(values)];
}

function isHeaderCell(value) {
  return ["上行", "下行", "首班车", "末班车"].some((header) => value.includes(header));
}
