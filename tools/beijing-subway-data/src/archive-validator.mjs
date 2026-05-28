export function validateArchive(archive) {
  const errors = [];
  const lineIds = new Set(archive.lines.map((line) => line.lineId));
  const profileIds = new Set(archive.timetableProfiles.map((profile) => profile.profileId));
  const sourceIds = new Set(archive.dataSources.map((source) => source.sourceId));
  const stations = archive.lines.flatMap((line) => line.stations.map((station) => ({ ...station, lineId: line.lineId })));
  const stationIds = new Set(stations.map((station) => station.stationId));

  duplicateErrors(errors, "lineId", archive.lines.map((line) => line.lineId));
  duplicateErrors(errors, "stationId", stations.map((station) => station.stationId));
  duplicateErrors(errors, "stationGroupId", archive.stationGroups.map((group) => group.stationGroupId));
  duplicateErrors(errors, "segmentId", archive.timetableSegments.map((segment) => segment.segmentId));
  duplicateErrors(errors, "sourceId", archive.dataSources.map((source) => source.sourceId));
  duplicateErrors(errors, "windowId", archive.serviceWindows.map((window) => window.windowId));

  for (const line of archive.lines) {
    const sortedOrders = line.stations.map((station) => station.order).sort((a, b) => a - b);
    sortedOrders.forEach((order, index) => {
      if (order !== index + 1) errors.push(`${line.name} 站点顺序不连续`);
    });
  }

  for (const segment of archive.timetableSegments) {
    if (!lineIds.has(segment.lineId)) errors.push(`区间引用不存在的线路: ${segment.segmentId}`);
    if (!profileIds.has(segment.profileId)) errors.push(`区间引用不存在的日历: ${segment.segmentId}`);
    if (!stationIds.has(segment.fromStationId) || !stationIds.has(segment.toStationId)) {
      errors.push(`区间引用不存在的站点: ${segment.segmentId}`);
    }
    if (segment.durationSeconds <= 0) errors.push(`区间耗时必须大于 0: ${segment.segmentId}`);
    if (!validSegmentSourceTypes.has(segment.sourceType)) errors.push(`区间耗时来源无效: ${segment.segmentId}`);
  }

  for (const window of archive.serviceWindows) {
    if (!lineIds.has(window.lineId)) errors.push(`服务窗口引用不存在的线路: ${window.windowId}`);
    if (!profileIds.has(window.profileId)) errors.push(`服务窗口引用不存在的日历: ${window.windowId}`);
    if (!stationIds.has(window.stationId) || !stationIds.has(window.terminalStationId)) {
      errors.push(`服务窗口引用不存在的站点: ${window.windowId}`);
    }
    if (!sourceIds.has(window.sourceId)) errors.push(`服务窗口引用不存在的来源: ${window.windowId}`);
  }

  for (const line of archive.lines) {
    for (const profile of archive.timetableProfiles) {
      for (const direction of ["forward", "backward"]) {
        const expectedCount = Math.max(0, line.stations.length - 1);
        const actualCount = archive.timetableSegments.filter(
          (segment) => segment.lineId === line.lineId && segment.profileId === profile.profileId && segment.direction === direction,
        ).length;
        if (actualCount !== expectedCount) {
          errors.push(`${line.name}/${profile.profileId}/${direction} 区间数量 ${actualCount} 不等于 ${expectedCount}`);
        }
      }
    }
  }

  return errors;
}

const validSegmentSourceTypes = new Set(["timeDelta", "distanceEstimate", "manualFallback", "userCalibration", "unknown"]);

function duplicateErrors(errors, label, values) {
  const counts = new Map();
  values.forEach((value) => counts.set(value, (counts.get(value) || 0) + 1));
  for (const [value, count] of counts.entries()) {
    if (count > 1) errors.push(`重复的 ${label}: ${value}`);
  }
}
