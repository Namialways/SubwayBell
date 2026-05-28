export function normalizeTrainTime(value) {
  const cleaned = String(value || "").replace(/\s+/g, "").trim();
  if (!cleaned || cleaned === "——" || cleaned === "-" || cleaned === "--") return null;
  const match = cleaned.match(/^(次日)?([0-2]?\d):([0-5]\d)$/);
  if (!match) return null;
  const hour = Number(match[2]);
  const minute = Number(match[3]);
  if (hour > 23) return null;
  return `${match[1] || ""}${String(hour).padStart(2, "0")}:${String(minute).padStart(2, "0")}`;
}

export function parseTrainTimeToMinutes(value) {
  const normalized = normalizeTrainTime(value);
  if (!normalized) return null;
  const nextDay = normalized.startsWith("次日");
  const time = nextDay ? normalized.slice(2) : normalized;
  const [hour, minute] = time.split(":").map(Number);
  return hour * 60 + minute + (nextDay ? 24 * 60 : 0);
}

export function diffSeconds(fromTime, toTime) {
  const from = parseTrainTimeToMinutes(fromTime);
  const to = parseTrainTimeToMinutes(toTime);
  if (from == null || to == null) return null;
  let diff = to - from;
  if (diff < 0) diff += 24 * 60;
  return diff * 60;
}

export function median(values) {
  if (values.length === 0) return null;
  const sorted = [...values].sort((a, b) => a - b);
  const mid = Math.floor(sorted.length / 2);
  return sorted.length % 2 === 0 ? (sorted[mid - 1] + sorted[mid]) / 2 : sorted[mid];
}

export function roundToNearest(value, step) {
  return Math.round(value / step) * step;
}
