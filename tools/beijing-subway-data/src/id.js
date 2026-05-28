import crypto from "node:crypto";
import { normalizeStationName } from "./html.js";

export function stableHash(value, length = 12) {
  return crypto.createHash("sha1").update(value).digest("hex").slice(0, length);
}

export function stationGroupId(stationName) {
  return `station-group-${stableHash(normalizeStationName(stationName))}`;
}

export function stationId(lineId, stationName, order) {
  return `${lineId}-${stableHash(`${normalizeStationName(stationName)}|${order}`, 10)}`;
}

export function segmentId(lineId, profileId, direction, fromStationId, toStationId) {
  return `${lineId}-${profileId}-${direction}-${stableHash(`${fromStationId}|${toStationId}`, 10)}`;
}

export function serviceWindowId(lineId, profileId, direction, stationName, terminalName, serviceKind, discriminator = "") {
  return `${lineId}-${profileId}-${direction}-${stableHash(`${stationName}|${terminalName}|${serviceKind}|${discriminator}`, 10)}`;
}
