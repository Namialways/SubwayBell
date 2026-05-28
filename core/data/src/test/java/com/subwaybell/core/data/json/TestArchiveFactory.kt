package com.subwaybell.core.data.json

fun validArchive() = SubwayBellArchive(
    schemaVersion = 3,
    exportedAt = "2026-05-25T00:00:00+08:00",
    settings = ArchiveSettings(
        advanceStationCount = 1,
        transferAlertMode = "vibrate",
        destinationAlertMode = "sound",
        calendarMode = "auto",
        locationTickSeconds = 15,
    ),
    stationGroups = listOf(
        ArchiveStationGroup("group-a", "A站", emptyList(), 39.0, 116.0, 250),
        ArchiveStationGroup("group-b", "B站", emptyList(), 39.1, 116.1, 250),
        ArchiveStationGroup("group-c", "C站", emptyList(), 39.2, 116.2, 250),
    ),
    lines = listOf(
        ArchiveLine(
            lineId = "line-1",
            name = "1号线",
            color = "#C23A30",
            isLoop = false,
            branchType = "none",
            layoutMode = "horizontal",
            stations = listOf(
                ArchiveStation("line-1-a", "group-a", "A站", emptyList(), 1, 39.0, 116.0, 250, false, ArchiveStationLayout(0, 0)),
                ArchiveStation("line-1-b", "group-b", "B站", emptyList(), 2, 39.1, 116.1, 250, true, ArchiveStationLayout(1, 0)),
                ArchiveStation("line-1-c", "group-c", "C站", emptyList(), 3, 39.2, 116.2, 250, false, ArchiveStationLayout(2, 0)),
            ),
        ),
    ),
    transferRelations = listOf(
        ArchiveTransferRelation(
            transferId = "transfer-1",
            fromStationId = "line-1-b",
            toStationId = "line-1-c",
            fromLineId = "line-1",
            toLineId = "line-1",
            walkingMinutes = 3,
            samePlatform = false,
            notes = null,
        ),
    ),
    timetableProfiles = listOf(
        ArchiveTimetableProfile("workday", "工作日", "weekday", true),
    ),
    timetableSegments = listOf(
        ArchiveTimetableSegment("seg-a-b", "line-1", "workday", "line-1-a", "line-1-b", "forward", 120),
        ArchiveTimetableSegment("seg-b-c", "line-1", "workday", "line-1-b", "line-1-c", "forward", 150),
    ),
    directionOverrides = listOf(
        ArchiveDirectionOverride(
            overrideId = "override-1",
            lineId = "line-1",
            fromStationId = "line-1-a",
            toStationId = "line-1-b",
            selectedDirection = "forward",
            createdAtEpochMillis = 1,
            updatedAtEpochMillis = 1,
        ),
    ),
    dataSources = listOf(
        ArchiveDataSource(
            sourceId = "bjsubway-smcsj-2026-05-28",
            operator = "北京地铁",
            url = "https://www.bjsubway.com/station/smcsj/",
            fetchedAt = "2026-05-28T00:00:00+08:00",
            contentHash = "sha256:test",
            notes = "首末车时间",
        ),
    ),
    serviceWindows = listOf(
        ArchiveServiceWindow(
            windowId = "window-1",
            lineId = "line-1",
            profileId = "workday",
            direction = "forward",
            stationId = "line-1-a",
            terminalStationId = "line-1-c",
            serviceKind = "full",
            firstTrain = "05:10",
            lastTrain = "23:10",
            sourceId = "bjsubway-smcsj-2026-05-28",
        ),
    ),
    routePresets = listOf(
        ArchiveRoutePreset(
            routeId = "home-work",
            name = "家到公司",
            startStationId = "line-1-a",
            transferStationIds = listOf("line-1-b"),
            endStationId = "line-1-c",
            createdAt = 1,
            updatedAt = 1,
        ),
    ),
)
