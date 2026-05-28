import { segmentId } from "./id.js";
import { diffSeconds, median, roundToNearest } from "./time.js";

export function deriveSegments({ lineId, profileId, direction, stations, stationIdsByName, windows, distances, speedType }) {
  const route = direction === "forward" ? stations : [...stations].reverse();
  const windowsByStation = new Map(
    windows
      .filter((window) => window.direction === direction)
      .map((window) => [window.stationName, window]),
  );
  const distanceByPair = new Map();
  for (const distance of distances) {
    distanceByPair.set(`${distance.fromStationName}|${distance.toStationName}`, distance.distanceMeters);
    distanceByPair.set(`${distance.toStationName}|${distance.fromStationName}`, distance.distanceMeters);
  }

  const segments = [];
  const report = [];
  for (let index = 0; index < route.length - 1; index += 1) {
    const fromStationName = route[index];
    const toStationName = route[index + 1];
    const candidates = candidateDurations(
      windowsByStation.get(fromStationName),
      windowsByStation.get(toStationName),
    );
    const distanceMeters = distanceByPair.get(`${fromStationName}|${toStationName}`);
    const derived = chooseDuration(candidates, distanceMeters, speedType);
    const fromStationId = stationIdsByName.get(fromStationName);
    const toStationId = stationIdsByName.get(toStationName);
    segments.push({
      segmentId: segmentId(lineId, profileId, direction, fromStationId, toStationId),
      lineId,
      profileId,
      fromStationId,
      toStationId,
      direction,
      durationSeconds: derived.durationSeconds,
      sourceType: derived.sourceType,
      isUserCalibrated: false,
    });
    report.push({
      lineId,
      profileId,
      direction,
      fromStationName,
      toStationName,
      distanceMeters: distanceMeters || null,
      sourceType: derived.sourceType,
      durationSeconds: derived.durationSeconds,
    });
  }
  return { segments, report };
}

function candidateDurations(fromWindow, toWindow) {
  if (!fromWindow || !toWindow) return [];
  return [diffSeconds(fromWindow.firstTrain, toWindow.firstTrain), diffSeconds(fromWindow.lastTrain, toWindow.lastTrain)]
    .filter((value) => value != null && value >= 45 && value <= 1200);
}

function chooseDuration(candidates, distanceMeters, speedType) {
  if (candidates.length > 0) {
    return {
      durationSeconds: roundToNearest(median(candidates), 15),
      sourceType: "timeDelta",
    };
  }
  if (distanceMeters) {
    const cruiseMetersPerSecond = speedType === "airport" ? 19.44 : 9.72;
    const estimated = clamp(distanceMeters / cruiseMetersPerSecond + 30, 75, 1200);
    return {
      durationSeconds: roundToNearest(estimated, 15),
      sourceType: "distanceEstimate",
    };
  }
  return {
    durationSeconds: 150,
    sourceType: "manualFallback",
  };
}

function clamp(value, min, max) {
  return Math.max(min, Math.min(max, value));
}
