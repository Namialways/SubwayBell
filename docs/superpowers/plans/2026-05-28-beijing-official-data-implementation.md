# Beijing Official Data Import Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a maintainable official Beijing subway default data pipeline that generates a bundled `default_subway_archive.json` and imports it automatically on first app launch.

**Architecture:** Keep the app runtime offline: Android only reads a bundled archive, while `tools/beijing-subway-data/` fetches/parses official websites during development. Upgrade the archive to schema v3 so generated data can preserve source records and station-level first/last-train service windows, while the current reminder engine continues to consume derived adjacent-station `timetableSegments`. Persist v3 metadata in Room so import/export remains lossless.

**Tech Stack:** Kotlin, kotlinx.serialization, Room, DataStore, Hilt, JUnit, Android assets, Node.js built-ins, official Beijing subway operator web pages.

---

## Scope

This plan covers:
- archive schema v3 with `dataSources` and `serviceWindows`
- Room persistence and migration for the new metadata
- first-launch bundled archive import from `app/src/main/assets/default_subway_archive.json`
- an offline Node.js generator under `tools/beijing-subway-data/`
- official source parsing for the confirmed Beijing subway operator pages
- validation tests for generated archives and source parser fixtures
- documentation updates for the data workflow

This plan does not cover:
- making the runtime reminder engine consume `serviceWindows`
- a full station departure table model
- in-app web scraping
- manual UI restore button for official default data, except for repository support

## Reference Spec

- `docs/superpowers/specs/2026-05-28-beijing-official-data-design.md`

Official source groups from the spec:
- 北京地铁首末车时间: `https://www.bjsubway.com/station/smcsj/`
- 北京地铁站间距: `https://www.bjsubway.com/station/zjgls/`
- 北京地铁列车时刻表入口: `https://www.bjsubway.com/station/fwss/linefs/`
- 京港地铁线路页: `https://www.mtr.bj.cn/service/line/timetable/line-4`, `line-14`, `line-16`, `line-17`
- 北京市轨道交通运营管理有限公司: `https://www.bjmoa.cn/stationList_346.html`

## Planned File Structure

```text
core/data/
  src/main/java/com/subwaybell/core/data/json/SubwayBellArchive.kt
  src/main/java/com/subwaybell/core/data/json/SubwayBellJsonValidator.kt
  src/main/java/com/subwaybell/core/data/db/SubwayBellDatabase.kt
  src/main/java/com/subwaybell/core/data/db/SubwayBellDao.kt
  src/main/java/com/subwaybell/core/data/db/entity/DataSourceEntity.kt
  src/main/java/com/subwaybell/core/data/db/entity/ServiceWindowEntity.kt
  src/main/java/com/subwaybell/core/data/di/DataModule.kt
  src/main/java/com/subwaybell/core/data/repository/DefaultArchiveInstaller.kt
  src/main/java/com/subwaybell/core/data/repository/SettingsRepository.kt
  src/main/java/com/subwaybell/core/data/repository/SubwayArchiveMapper.kt
  src/main/java/com/subwaybell/core/data/repository/SubwayArchiveRepository.kt
  src/main/java/com/subwaybell/core/data/repository/SubwayDataRepository.kt
  src/test/java/com/subwaybell/core/data/json/TestArchiveFactory.kt
  src/test/java/com/subwaybell/core/data/json/SubwayBellJsonCodecTest.kt
  src/test/java/com/subwaybell/core/data/json/SubwayBellJsonValidatorTest.kt
  src/test/java/com/subwaybell/core/data/repository/DefaultArchiveInstallerTest.kt
  src/test/java/com/subwaybell/core/data/repository/SettingsRepositoryTest.kt
  src/test/java/com/subwaybell/core/data/repository/SubwayArchiveMapperTest.kt
  src/androidTest/java/com/subwaybell/core/data/repository/SubwayDataRepositoryTest.kt
  src/androidTest/java/com/subwaybell/core/data/repository/SubwayArchiveRepositoryTest.kt
app/
  src/main/assets/default_subway_archive.json
  src/main/java/com/subwaybell/app/MainActivity.kt
  src/test/java/com/subwaybell/app/DefaultArchiveAssetTest.kt
tools/beijing-subway-data/
  README.md
  package.json
  config/line-sources.json
  src/generate-default-archive.mjs
  src/archive-validator.mjs
  src/id.js
  src/time.js
  src/sources/bjsubway.js
  src/sources/mtr.js
  src/sources/bjmoa.js
  src/derive-segments.js
  test/fixtures/bjsubway-smcsj.html
  test/fixtures/bjsubway-zjgls.html
  test/fixtures/mtr-line-4.html
  test/fixtures/bjmoa-station-list.html
  test/*.test.mjs
  build/source-manifest.json
  build/report.md
docs/subway-data-maintenance.md
```

## Task 1: Upgrade Archive Schema To v3

**Files:**
- Modify: `core/data/src/main/java/com/subwaybell/core/data/json/SubwayBellArchive.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/json/SubwayBellJsonValidator.kt`
- Modify: `core/data/src/test/java/com/subwaybell/core/data/json/TestArchiveFactory.kt`
- Modify: `core/data/src/test/java/com/subwaybell/core/data/json/SubwayBellJsonCodecTest.kt`
- Modify: `core/data/src/test/java/com/subwaybell/core/data/json/SubwayBellJsonValidatorTest.kt`

- [ ] **Step 1: Write failing codec tests**

Add tests proving:
- v3 archives round-trip `dataSources` and `serviceWindows`
- legacy v1/v2 archives that omit the new fields decode with empty lists
- encoded v3 JSON contains `dataSources` and `serviceWindows`

Example test data shape:

```kotlin
val archive = validArchive().copy(
    schemaVersion = 3,
    dataSources = listOf(
        ArchiveDataSource(
            sourceId = "bjsubway-smcsj-2026-05-28",
            operator = "北京地铁",
            url = "https://www.bjsubway.com/station/smcsj/",
            fetchedAt = "2026-05-28T00:00:00+08:00",
            contentHash = "sha256:test",
            notes = "首末车时间"
        )
    ),
    serviceWindows = listOf(
        ArchiveServiceWindow(
            windowId = "window-1",
            lineId = "line-1",
            profileId = "weekday",
            direction = "forward",
            stationId = "line-1-a",
            terminalStationId = "line-1-c",
            serviceKind = "full",
            firstTrain = "05:10",
            lastTrain = "23:10",
            sourceId = "bjsubway-smcsj-2026-05-28"
        )
    )
)
```

Run:
`gradle :core:data:testDebugUnitTest --tests com.subwaybell.core.data.json.SubwayBellJsonCodecTest`

Expected:
FAIL because the DTO fields do not exist yet.

- [ ] **Step 2: Add v3 archive DTOs**

In `SubwayBellArchive.kt`, add defaulted fields:

```kotlin
val dataSources: List<ArchiveDataSource> = emptyList(),
val serviceWindows: List<ArchiveServiceWindow> = emptyList(),
```

Add serializable classes:

```kotlin
@Serializable
data class ArchiveDataSource(
    val sourceId: String,
    val operator: String,
    val url: String,
    val fetchedAt: String,
    val contentHash: String,
    val notes: String? = null,
)

@Serializable
data class ArchiveServiceWindow(
    val windowId: String,
    val lineId: String,
    val profileId: String,
    val direction: String,
    val stationId: String,
    val terminalStationId: String,
    val serviceKind: String,
    val firstTrain: String? = null,
    val lastTrain: String? = null,
    val sourceId: String,
)
```

- [ ] **Step 3: Write failing validator tests**

Cover:
- schema v3 is accepted
- duplicate `sourceId` is rejected
- duplicate `windowId` is rejected
- `serviceWindows` references missing line/profile/station/terminal/source are rejected
- invalid `direction` is rejected
- invalid `serviceKind` is rejected
- invalid train time is rejected
- both `firstTrain` and `lastTrain` missing is rejected

Run:
`gradle :core:data:testDebugUnitTest --tests com.subwaybell.core.data.json.SubwayBellJsonValidatorTest`

Expected:
FAIL for unsupported schema version and missing v3 rules.

- [ ] **Step 4: Implement validator rules**

In `SubwayBellJsonValidator.kt`:
- change supported schema versions to `setOf(1, 2, 3)`
- add duplicate checks for `sourceId` and `windowId`
- validate `direction in setOf("forward", "backward")`
- validate `serviceKind in setOf("full", "short_turn", "temporary", "unknown")`
- validate train time with `HH:mm` or `次日H:mm`
- validate all `serviceWindows` graph references

Keep error messages in Chinese because import errors are user-facing.

- [ ] **Step 5: Rerun archive unit tests**

Run:
`gradle :core:data:testDebugUnitTest --tests com.subwaybell.core.data.json.SubwayBellJsonCodecTest --tests com.subwaybell.core.data.json.SubwayBellJsonValidatorTest`

Expected:
PASS.

- [ ] **Step 6: Commit**

```bash
git add core/data/src/main/java/com/subwaybell/core/data/json/SubwayBellArchive.kt core/data/src/main/java/com/subwaybell/core/data/json/SubwayBellJsonValidator.kt core/data/src/test/java/com/subwaybell/core/data/json/TestArchiveFactory.kt core/data/src/test/java/com/subwaybell/core/data/json/SubwayBellJsonCodecTest.kt core/data/src/test/java/com/subwaybell/core/data/json/SubwayBellJsonValidatorTest.kt
git commit -m "feat: add archive schema v3 metadata"
```

## Task 2: Persist v3 Metadata In Room

**Files:**
- Create: `core/data/src/main/java/com/subwaybell/core/data/db/entity/DataSourceEntity.kt`
- Create: `core/data/src/main/java/com/subwaybell/core/data/db/entity/ServiceWindowEntity.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/db/SubwayBellDatabase.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/db/SubwayBellDao.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/di/DataModule.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayArchiveMapper.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayDataRepository.kt`
- Modify: `core/data/src/test/java/com/subwaybell/core/data/repository/SubwayArchiveMapperTest.kt`
- Modify: `core/data/src/androidTest/java/com/subwaybell/core/data/repository/SubwayDataRepositoryTest.kt`
- Modify: `core/data/src/androidTest/java/com/subwaybell/core/data/repository/SubwayArchiveRepositoryTest.kt`

- [ ] **Step 1: Write failing mapper tests**

Add tests that:
- `SubwayArchiveMapper.archiveToEntities()` maps `dataSources` and `serviceWindows`
- `SubwayArchiveMapper.entitiesToArchive()` exports `schemaVersion = 3`
- archive-to-entities-to-archive preserves the new lists exactly

Run:
`gradle :core:data:testDebugUnitTest --tests com.subwaybell.core.data.repository.SubwayArchiveMapperTest`

Expected:
FAIL because entity fields and mapper support do not exist.

- [ ] **Step 2: Add Room entities**

Create `DataSourceEntity`:

```kotlin
@Entity(tableName = "data_sources")
data class DataSourceEntity(
    @PrimaryKey val sourceId: String,
    val operator: String,
    val url: String,
    val fetchedAt: String,
    val contentHash: String,
    val notes: String?,
)
```

Create `ServiceWindowEntity`:

```kotlin
@Entity(
    tableName = "service_windows",
    indices = [
        Index("lineId"),
        Index("profileId"),
        Index("stationId"),
        Index("terminalStationId"),
        Index("sourceId"),
    ],
)
data class ServiceWindowEntity(
    @PrimaryKey val windowId: String,
    val lineId: String,
    val profileId: String,
    val direction: String,
    val stationId: String,
    val terminalStationId: String,
    val serviceKind: String,
    val firstTrain: String?,
    val lastTrain: String?,
    val sourceId: String,
)
```

Use indices first; avoid foreign keys until generator data is stable, because archive validation already enforces graph integrity and import order is controlled.

- [ ] **Step 3: Add database migration**

In `SubwayBellDatabase.kt`:
- add both entities to `@Database`
- bump `version = 2`
- add `MIGRATION_1_2` that creates `data_sources` and `service_windows`

In `DataModule.kt`, add:

```kotlin
.addMigrations(SubwayBellDatabase.MIGRATION_1_2)
```

Do not use destructive migration for this slice.

- [ ] **Step 4: Add a Room migration test**

Add an Android test that creates a version 1 database, inserts at least one existing line/station graph, closes it, reopens with `MIGRATION_1_2`, and verifies:
- existing v1 data is still present
- `data_sources` and `service_windows` tables exist
- database opens without destructive migration

Run:
`gradle :core:data:connectedDebugAndroidTest --tests com.subwaybell.core.data.db.SubwayBellDatabaseMigrationTest`

Expected:
PASS on a connected device/emulator. If no device is available, `compileDebugAndroidTestKotlin` must still pass.

- [ ] **Step 5: Add DAO methods and replace flow**

In `SubwayBellDao.kt` add:
- `getDataSources()`
- `getServiceWindows()`
- `insertDataSources(...)`
- `insertServiceWindows(...)`
- `clearServiceWindows()`
- `clearDataSources()`
- `countLines()`

Update `replaceSubwayData(...)` to accept and insert `dataSources` and `serviceWindows`. Clear order:
1. service windows
2. data sources
3. existing dependent route/timetable/line tables

Insert order:
1. station groups, lines, stations
2. transfer relations, timetable profiles, timetable segments
3. data sources
4. service windows
5. direction overrides and route presets

- [ ] **Step 6: Update mapper and repository**

In `SubwayArchiveMapper.kt`:
- set `SchemaVersion = 3`
- map `ArchiveDataSource` to/from `DataSourceEntity`
- map `ArchiveServiceWindow` to/from `ServiceWindowEntity`
- add new fields to `SubwayDataEntities`

In `SubwayDataRepository.kt`:
- pass `entities.dataSources` and `entities.serviceWindows` to `dao.replaceSubwayData(...)`
- include `dao.getDataSources()` and `dao.getServiceWindows()` in `exportArchive(...)`
- add `suspend fun hasAnyLines(): Boolean = dao.countLines() > 0`

- [ ] **Step 7: Add repository persistence tests**

Update android tests so importing an archive with v3 metadata and exporting it returns the same metadata.

Run:
`gradle :core:data:connectedDebugAndroidTest --tests com.subwaybell.core.data.repository.SubwayDataRepositoryTest --tests com.subwaybell.core.data.repository.SubwayArchiveRepositoryTest`

Expected:
PASS on a connected device/emulator. If no device is available, `compileDebugAndroidTestKotlin` must still pass and the final handoff must say the connected test was not run.

- [ ] **Step 8: Rerun JVM tests**

Run:
`gradle :core:data:testDebugUnitTest`

Expected:
PASS.

- [ ] **Step 9: Commit**

```bash
git add core/data/src/main/java/com/subwaybell/core/data/db core/data/src/main/java/com/subwaybell/core/data/di/DataModule.kt core/data/src/main/java/com/subwaybell/core/data/repository core/data/src/test/java/com/subwaybell/core/data/repository core/data/src/androidTest/java/com/subwaybell/core/data/repository
git commit -m "feat: persist archive v3 metadata"
```

## Task 3: Add Bundled Default Archive Installer

**Files:**
- Create: `core/data/src/main/java/com/subwaybell/core/data/repository/DefaultArchiveInstaller.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/di/DataModule.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/repository/SettingsRepository.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayArchiveRepository.kt`
- Modify: `app/src/main/java/com/subwaybell/app/MainActivity.kt`
- Create: `core/data/src/test/java/com/subwaybell/core/data/repository/DefaultArchiveInstallerTest.kt`
- Modify: `core/data/src/test/java/com/subwaybell/core/data/repository/SettingsRepositoryTest.kt`

- [ ] **Step 1: Write failing installer unit tests**

Use a fake archive reader and fake repositories where possible.

Cover:
- installer imports bundled archive when `hasAnyLines() == false`
- installer does nothing when `hasAnyLines() == true`
- installer records default archive content hash after successful import
- `restoreDefaultArchive()` imports even when local data exists
- importer failures do not mark the hash as installed

Run:
`gradle :core:data:testDebugUnitTest --tests com.subwaybell.core.data.repository.DefaultArchiveInstallerTest --tests com.subwaybell.core.data.repository.SettingsRepositoryTest`

Expected:
FAIL because the installer and setting do not exist.

- [ ] **Step 2: Add default archive marker settings**

In `SettingsRepository.kt`, add:
- `val installedDefaultArchiveHash: Flow<String?>`
- `suspend fun markDefaultArchiveInstalled(contentHash: String)`
- `suspend fun clearDefaultArchiveInstalled()`

Use a new DataStore key:

```kotlin
val InstalledDefaultArchiveHash = stringPreferencesKey("installed_default_archive_hash")
```

- [ ] **Step 3: Implement asset reader and installer**

Create `DefaultArchiveInstaller.kt`:

```kotlin
interface DefaultArchiveReader {
    suspend fun readDefaultArchive(): String
}

class AssetDefaultArchiveReader @Inject constructor(
    @ApplicationContext private val context: Context,
) : DefaultArchiveReader {
    override suspend fun readDefaultArchive(): String =
        context.assets.open("default_subway_archive.json").bufferedReader().use { it.readText() }
}

class DefaultArchiveInstaller @Inject constructor(
    private val reader: DefaultArchiveReader,
    private val archiveRepository: SubwayArchiveRepository,
    private val dataRepository: SubwayDataRepository,
    private val settingsRepository: SettingsRepository,
    private val codec: SubwayBellJsonCodec = SubwayBellJsonCodec(),
) {
    suspend fun installIfEmpty(): Boolean { ... }
    suspend fun restoreDefaultArchive(): Boolean { ... }
}
```

Hash the raw JSON with SHA-256 and store it after successful import.

- [ ] **Step 4: Wire Hilt providers**

In `DataModule.kt`:
- provide `DefaultArchiveReader`
- provide/inject `DefaultArchiveInstaller`

- [ ] **Step 5: Call installer on startup**

In `MainActivity.kt`, after pending import recovery:

```kotlin
lifecycleScope.launch {
    subwayArchiveRepository.recoverPendingImportIfNeeded()
    defaultArchiveInstaller.installIfEmpty()
}
```

Keep this silent on success. If a failure is surfaced later in UI, the message must be Chinese.

- [ ] **Step 6: Rerun installer tests and compile**

Run:
`gradle :core:data:testDebugUnitTest --tests com.subwaybell.core.data.repository.DefaultArchiveInstallerTest --tests com.subwaybell.core.data.repository.SettingsRepositoryTest :app:compileDebugKotlin`

Expected:
PASS.

- [ ] **Step 7: Commit**

```bash
git add core/data/src/main/java/com/subwaybell/core/data/repository/DefaultArchiveInstaller.kt core/data/src/main/java/com/subwaybell/core/data/di/DataModule.kt core/data/src/main/java/com/subwaybell/core/data/repository/SettingsRepository.kt app/src/main/java/com/subwaybell/app/MainActivity.kt core/data/src/test/java/com/subwaybell/core/data/repository
git commit -m "feat: install bundled subway archive on first launch"
```

## Task 4: Build Official Data Generator

**Files:**
- Create: `tools/beijing-subway-data/package.json`
- Create: `tools/beijing-subway-data/README.md`
- Create: `tools/beijing-subway-data/config/line-sources.json`
- Create: `tools/beijing-subway-data/src/generate-default-archive.mjs`
- Create: `tools/beijing-subway-data/src/archive-validator.mjs`
- Create: `tools/beijing-subway-data/src/id.js`
- Create: `tools/beijing-subway-data/src/time.js`
- Create: `tools/beijing-subway-data/src/sources/bjsubway.js`
- Create: `tools/beijing-subway-data/src/sources/mtr.js`
- Create: `tools/beijing-subway-data/src/sources/bjmoa.js`
- Create: `tools/beijing-subway-data/src/derive-segments.js`
- Create: `tools/beijing-subway-data/test/*.test.mjs`
- Create: `tools/beijing-subway-data/test/fixtures/*.html`
- Create: `tools/beijing-subway-data/build/.gitkeep`

- [ ] **Step 1: Write parser fixture tests**

Use small saved HTML fixtures, not live network calls, for tests.

Cover:
- Beijing Subway GBK/GB18030 first/last-train table parsing
- Beijing Subway station distance table parsing
- MTR Nuxt `window.__NUXT__` parsing
- BJMOA station list parsing if the source structure is confirmed
- `HH:mm` and `次日H:mm` time parsing
- rejection of out-of-range train times such as `25:99`
- ID generation stability
- segment derivation median and fallback rules

Run:
`node --test tools/beijing-subway-data/test/*.test.mjs`

Expected:
FAIL because the tool does not exist.

- [ ] **Step 2: Add generator-readable line source config**

Create `config/line-sources.json` with one entry per line:

```json
{
  "lines": [
    {
      "lineKey": "bjsubway-line-1-batong",
      "displayName": "1号线八通线",
      "operator": "北京地铁",
      "primarySource": "bjsubway",
      "sourceLineName": "1号线八通线",
      "profiles": ["weekday", "weekend_holiday"],
      "status": "confirmed"
    }
  ],
  "unconfirmedOfficialSources": ["西郊线", "亦庄T1线"]
}
```

This file is the single coverage table for the generator and report.

- [ ] **Step 3: Implement source fetch and snapshot support**

In each source parser:
- fetch live HTML when network succeeds
- decode Beijing Subway pages with `TextDecoder("gb18030")`
- parse MTR pages as UTF-8 and evaluate only the `window.__NUXT__ = ...` payload with Node `vm`
- write raw snapshots under `tools/beijing-subway-data/build/snapshots/`
- if live fetch fails and a snapshot exists, continue from the snapshot and mark the report

Do not make Android app runtime depend on network.

- [ ] **Step 4: Implement archive generation**

Generate:
- `stationGroups`
- `lines`
- `timetableProfiles` with `weekday` and `weekend_holiday`
- `timetableSegments`
- `serviceWindows`
- `dataSources`
- empty `routePresets`
- empty `directionOverrides`
- default Chinese-friendly settings matching the app defaults

When an official source does not distinguish weekday and weekend/holiday data, generate both profiles from the same source rows and mark that source as "未区分工作日/节假日" in `build/report.md`.

Segment derivation must follow the spec:
1. same direction + terminal + service kind consecutive station deltas
2. support `HH:mm` and `次日H:mm`
3. accept 45s-1200s deltas
4. median, rounded to 15s
5. distance fallback by line type
6. 150s manual fallback if no distance exists

- [ ] **Step 5: Implement Node archive validator**

Validate generated JSON before writing the app asset:
- unique IDs
- station order continuity
- service window graph references
- segment graph references
- segment duration > 0
- adjacent segment coverage for each confirmed line/profile/direction
- all confirmed source lines either generated or listed as failed in `build/report.md`

- [ ] **Step 6: Implement report and manifest**

Write:
- `tools/beijing-subway-data/build/source-manifest.json`
- `tools/beijing-subway-data/build/report.md`

Report must include:
- source URLs
- fetch timestamps
- content hashes
- lines generated
- lines missing
- estimated segment counts
- manual fallback segment counts
- unconfirmed official source items for 西郊线 and 亦庄T1线 until confirmed

- [ ] **Step 7: Rerun parser tests**

Run:
`node --test tools/beijing-subway-data/test/*.test.mjs`

Expected:
PASS.

- [ ] **Step 8: Commit**

```bash
git add tools/beijing-subway-data
git commit -m "feat: add Beijing subway data generator"
```

## Task 5: Generate And Validate Bundled Archive

**Files:**
- Create: `app/src/main/assets/default_subway_archive.json`
- Create: `app/src/test/java/com/subwaybell/app/DefaultArchiveAssetTest.kt`
- Modify: `app/build.gradle.kts`
- Modify: `tools/beijing-subway-data/build/source-manifest.json`
- Modify: `tools/beijing-subway-data/build/report.md`

- [ ] **Step 1: Add failing app asset test**

Add a JVM test that reads the asset path from the app module working directory:

```kotlin
@Test
fun defaultArchiveAssetIsValid() {
    val rawJson = File("src/main/assets/default_subway_archive.json").readText()
    val archive = SubwayBellJsonCodec().decode(rawJson)
    val errors = SubwayBellJsonValidator().validate(archive)
    assertEquals(emptyList<String>(), errors)
    assertTrue(archive.lines.isNotEmpty())
    assertTrue(archive.timetableSegments.all { it.durationSeconds > 0 })
}
```

If needed, add `testImplementation(project(":core:data"))` to `app/build.gradle.kts`; it is usually already visible through `implementation(project(":core:data"))`, but keep the test dependency explicit if Gradle requires it.

Run:
`gradle :app:testDebugUnitTest --tests com.subwaybell.app.DefaultArchiveAssetTest`

Expected:
FAIL because the asset does not exist yet.

- [ ] **Step 2: Run the generator against official sources**

Run:
`node tools/beijing-subway-data/src/generate-default-archive.mjs`

Expected:
- writes `app/src/main/assets/default_subway_archive.json`
- writes `tools/beijing-subway-data/build/source-manifest.json`
- writes `tools/beijing-subway-data/build/report.md`
- exits non-zero if confirmed official source lines cannot be generated and are not explicitly reported

- [ ] **Step 3: Inspect generated report**

Check:
- Beijing Subway source lines are present
- MTR lines 4号线-大兴线、14号线、16号线、17号线 are present
- BJMOA lines 19号线、燕房线、大兴机场线 are either present or the parser reports a concrete source mismatch
- 西郊线 and 亦庄T1线 remain clearly marked as official-source-unconfirmed unless a source was confirmed during implementation
- manual fallback segment count is low and every fallback is named

- [ ] **Step 4: Run validator and app asset test**

Run:
`node --test tools/beijing-subway-data/test/*.test.mjs`

Run:
`gradle :app:testDebugUnitTest --tests com.subwaybell.app.DefaultArchiveAssetTest`

Expected:
PASS.

- [ ] **Step 5: Run broader compile checks**

Run:
`gradle :core:data:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug`

Expected:
PASS.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/assets/default_subway_archive.json app/src/test/java/com/subwaybell/app/DefaultArchiveAssetTest.kt app/build.gradle.kts tools/beijing-subway-data/build/source-manifest.json tools/beijing-subway-data/build/report.md
git commit -m "data: bundle official Beijing subway archive"
```

## Task 6: Document Data Maintenance Workflow

**Files:**
- Create: `docs/subway-data-maintenance.md`
- Modify: `docs/superpowers/specs/2026-05-28-beijing-official-data-design.md` if implementation differs from the spec
- Modify: `README.md` if it already has a development section

- [ ] **Step 1: Write maintenance docs**

Document in Chinese:
- why the app bundles data instead of scraping at runtime
- how to rerun the generator
- how to inspect `build/report.md`
- how to handle changed official page structure
- how to manually override with JSON from the app
- what `serviceWindows` means and why the reminder engine still uses `timetableSegments`
- known limitations for 西郊线 and 亦庄T1线 if official sources remain unconfirmed

- [ ] **Step 2: Cross-check docs against generated report**

Ensure the docs do not claim full coverage for any line that the report marks missing or unconfirmed.

- [ ] **Step 3: Commit**

```bash
git add docs/subway-data-maintenance.md docs/superpowers/specs/2026-05-28-beijing-official-data-design.md README.md
git commit -m "docs: document subway data maintenance"
```

## Final Verification

Run:
`node --test tools/beijing-subway-data/test/*.test.mjs`

Run:
`node tools/beijing-subway-data/src/generate-default-archive.mjs`

Run:
`gradle :core:data:testDebugUnitTest :app:testDebugUnitTest :app:assembleDebug`

If an Android device/emulator is available, also run:
`gradle :core:data:connectedDebugAndroidTest`

Manual check:
- install a fresh debug build
- confirm the app starts with Beijing subway line data already present
- confirm existing local line data is not overwritten on subsequent launches
- export JSON and confirm `schemaVersion = 3`
- confirm app-visible text remains Chinese

## Review Checklist

- schema v3 imports legacy v1/v2 archives without breaking user data
- `dataSources` and `serviceWindows` survive import/export
- generated archive validates with Kotlin validator and Node validator
- first launch imports the bundled archive only when local DB is empty
- no Android runtime web scraping is introduced
- source report links every generated line to an official source or clearly flags it as unconfirmed/missing
- all UI-visible strings added by this work are Chinese
- unrelated untracked Gradle wrapper files are not staged unless the user explicitly asks
