import { extractRows, extractTables, normalizeStationName } from "../html.js";
import { normalizeTrainTime } from "../time.js";

export function parseBjmoaFirstLast(html) {
  const active = activeLine(html);
  const windows = [];
  const stationOrders = [];

  extractTables(html)
    .map(extractRows)
    .filter((rows) => rows[0]?.[0]?.text.includes("上") || rows[0]?.[0]?.text.includes("下"))
    .forEach((rows, tableIndex) => {
      const direction = tableIndex === 0 ? "forward" : "backward";
      const tableStations = [];
      for (const cells of rows.slice(1)) {
        if (cells.length < 3) continue;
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
    lineName: active.name,
    color: active.color,
    stations: unique(stations),
    windows,
  };
}

export function parseBjmoaDistances(html) {
  const distances = [];
  const tables = extractTables(html).map(extractRows);
  for (const rows of tables) {
    if (!rows[0]?.[0]?.text.includes("起始站名")) continue;
    for (const cells of rows.slice(1)) {
      if (cells.length < 3) continue;
      const fromStationName = normalizeStationName(cells[0].text);
      const toStationName = normalizeStationName(cells[1].text);
      const distanceMeters = Number(cells[2].text.replace(/[^\d]/g, ""));
      if (fromStationName && toStationName && Number.isFinite(distanceMeters) && distanceMeters > 0) {
        distances.push({ fromStationName, toStationName, distanceMeters });
      }
    }
  }
  return distances;
}

function activeLine(html) {
  const match = html.match(/<a\s+class="cr"\s+data-color="([^"]+)"[^>]*>([\s\S]*?)<\/a>/i);
  if (!match) return { name: "", color: "#666666" };
  return {
    color: match[1],
    name: match[2].replace(/<[^>]+>/g, "").trim(),
  };
}

function unique(values) {
  return [...new Set(values)];
}
