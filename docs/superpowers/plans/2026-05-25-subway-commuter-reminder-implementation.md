# Subway Commuter Reminder Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a personal Android subway commute reminder app with offline route editing, JSON import/export, timetable-based reminders, transfer correction, and vibration/sound alerts.

**Architecture:** Use a Kotlin multi-module Android app with Compose UI, MVVM/UDF state management, a pure domain session engine, Room as the local source of truth, DataStore for settings, and a foreground service for active commute sessions. Keep the reminder engine independent from UI and Android framework APIs so it can be tested with normal JVM unit tests.

**Tech Stack:** Kotlin, Jetpack Compose, Navigation Compose, Hilt, Room, DataStore, Coroutines/Flow, kotlinx.serialization, Foreground Service, Fused Location Provider, WorkManager, JUnit.

---

## 1. Scope

This plan covers the first usable product, not a tiny MVP. It includes:

- Android project scaffold
- Domain models
- Direction inference
- Timetable profile selection
- Delay offset calculation
- Route session state machine
- Room persistence
- DataStore settings
- JSON import/export with overwrite update
- Compose UI shell
- Home/session screen
- Settings screen
- Route preset management
- Route preset create/edit/delete flow
- Line editor with node sequence and station search
- Foreground session service
- Location correction windows
- Vibration/sound alerts

If implementation becomes too large for one pass, split after Task 6. Tasks 1-6 produce the tested core; Tasks 7-13 produce the app UI and Android integrations.

## 2. Source Specs

- `docs/superpowers/specs/2026-05-25-subway-commuter-reminder-design.md`
- `docs/superpowers/specs/2026-05-25-subway-commuter-reminder-architecture.md`
- `docs/superpowers/specs/2026-05-25-subway-commuter-reminder-predev-decisions.md`
- `docs/superpowers/specs/2026-05-25-subway-commuter-reminder-domain-spec.md`

## 3. Planned File Structure

Create this project layout:

```text
settings.gradle.kts
build.gradle.kts
gradle/libs.versions.toml
app/
  build.gradle.kts
  src/main/AndroidManifest.xml
  src/main/java/com/subwaybell/app/SubwayBellApp.kt
  src/main/java/com/subwaybell/app/MainActivity.kt
core/common/
  build.gradle.kts
  src/main/java/com/subwaybell/core/common/time/ClockProvider.kt
  src/main/java/com/subwaybell/core/common/result/AppResult.kt
core/domain/
  build.gradle.kts
  src/main/java/com/subwaybell/core/domain/model/*.kt
  src/main/java/com/subwaybell/core/domain/session/*.kt
  src/test/java/com/subwaybell/core/domain/*.kt
core/data/
  build.gradle.kts
  src/main/java/com/subwaybell/core/data/db/*.kt
  src/main/java/com/subwaybell/core/data/json/*.kt
  src/main/java/com/subwaybell/core/data/repository/*.kt
  src/test/java/com/subwaybell/core/data/*.kt
core/location/
  build.gradle.kts
  src/main/java/com/subwaybell/core/location/*.kt
core/alerts/
  build.gradle.kts
  src/main/java/com/subwaybell/core/alerts/*.kt
core/ui/
  build.gradle.kts
  src/main/java/com/subwaybell/core/ui/theme/*.kt
  src/main/java/com/subwaybell/core/ui/component/*.kt
feature/home/
  build.gradle.kts
  src/main/java/com/subwaybell/feature/home/*.kt
feature/editor/
  build.gradle.kts
  src/main/java/com/subwaybell/feature/editor/*.kt
feature/settings/
  build.gradle.kts
  src/main/java/com/subwaybell/feature/settings/*.kt
feature/session/
  build.gradle.kts
  src/main/java/com/subwaybell/feature/session/*.kt
```

## 4. Task List

### Task 1: Scaffold Android Project

**Files:**

- Create: `settings.gradle.kts`
- Create: `build.gradle.kts`
- Create: `gradle/libs.versions.toml`
- Create: module `build.gradle.kts` files listed in Section 3
- Create: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/java/com/subwaybell/app/SubwayBellApp.kt`
- Create: `app/src/main/java/com/subwaybell/app/MainActivity.kt`

- [ ] **Step 1: Create module directories**

Create the modules in Section 3.

- [ ] **Step 2: Add Gradle settings**

Include modules:

```kotlin
include(
    ":app",
    ":core:common",
    ":core:domain",
    ":core:data",
    ":core:location",
    ":core:alerts",
    ":core:ui",
    ":feature:home",
    ":feature:editor",
    ":feature:settings",
    ":feature:session",
)
```

- [ ] **Step 3: Add Android app shell**

Create `MainActivity` with a minimal Compose `setContent`.

- [ ] **Step 4: Run project sync/build**

Run:

```powershell
.\gradlew :app:assembleDebug
```

Expected: build succeeds and creates a debug APK.

- [ ] **Step 5: Commit**

```powershell
git add .
git commit -m "chore: scaffold Android project"
```

### Task 2: Add Domain Models

**Files:**

- Create: `core/domain/src/main/java/com/subwaybell/core/domain/model/Line.kt`
- Create: `core/domain/src/main/java/com/subwaybell/core/domain/model/Station.kt`
- Create: `core/domain/src/main/java/com/subwaybell/core/domain/model/StationGroup.kt`
- Create: `core/domain/src/main/java/com/subwaybell/core/domain/model/TransferRelation.kt`
- Create: `core/domain/src/main/java/com/subwaybell/core/domain/model/TimetableProfile.kt`
- Create: `core/domain/src/main/java/com/subwaybell/core/domain/model/TimetableSegment.kt`
- Create: `core/domain/src/main/java/com/subwaybell/core/domain/model/RoutePreset.kt`
- Create: `core/domain/src/main/java/com/subwaybell/core/domain/model/ReminderSettings.kt`
- Create: `core/domain/src/main/java/com/subwaybell/core/domain/model/DirectionOverride.kt`
- Test: `core/domain/src/test/java/com/subwaybell/core/domain/model/DomainModelTest.kt`

- [ ] **Step 1: Write model tests**

Test defaults for `ReminderSettings`:

```kotlin
@Test
fun reminderSettings_defaultsMatchProductDecisions() {
    val settings = ReminderSettings.default()

    assertEquals(1, settings.advanceStationCount)
    assertEquals(AlertMode.Vibrate, settings.transferAlertMode)
    assertEquals(AlertMode.Sound, settings.destinationAlertMode)
    assertTrue(settings.enableTransferLocationCorrection)
    assertTrue(settings.enableDestinationLocationCorrection)
    assertEquals(15, settings.locationTickSeconds)
}
```

- [ ] **Step 2: Run test and verify failure**

```powershell
.\gradlew :core:domain:testDebugUnitTest --tests "*DomainModelTest"
```

Expected: fails because models do not exist.

- [ ] **Step 3: Implement data classes and enums**

Implement the fields from `2026-05-25-subway-commuter-reminder-domain-spec.md`.

- [ ] **Step 4: Run test and verify pass**

```powershell
.\gradlew :core:domain:testDebugUnitTest --tests "*DomainModelTest"
```

Expected: pass.

- [ ] **Step 5: Commit**

```powershell
git add core/domain
git commit -m "feat: add subway domain models"
```

### Task 3: Implement Direction Inference

**Files:**

- Create: `core/domain/src/main/java/com/subwaybell/core/domain/session/DirectionResolver.kt`
- Test: `core/domain/src/test/java/com/subwaybell/core/domain/session/DirectionResolverTest.kt`

- [ ] **Step 1: Write failing tests**

Cover:

- target order greater than start means `Forward`
- target order lower than start means `Backward`
- loop line chooses shorter direction
- ambiguous branch returns `NeedsUserConfirmation`
- matching `DirectionOverride` resolves an otherwise ambiguous branch

- [ ] **Step 2: Run tests and verify failure**

```powershell
.\gradlew :core:domain:testDebugUnitTest --tests "*DirectionResolverTest"
```

Expected: fails because resolver does not exist.

- [ ] **Step 3: Implement resolver**

Create a pure Kotlin resolver with no Android dependencies. It must accept existing direction overrides as input and return `NeedsUserConfirmation` only when no matching override exists.

- [ ] **Step 4: Add direction override repository contract**

Create `core/domain/src/main/java/com/subwaybell/core/domain/session/DirectionOverrideRepository.kt` with methods:

```kotlin
suspend fun findOverride(lineId: String, fromStationId: String, toStationId: String): DirectionOverride?
suspend fun saveOverride(override: DirectionOverride)
```

This is only a domain contract in this task; Room implementation happens in Task 7.

- [ ] **Step 5: Run tests**

```powershell
.\gradlew :core:domain:testDebugUnitTest --tests "*DirectionResolverTest"
```

Expected: pass.

- [ ] **Step 6: Commit**

```powershell
git add core/domain
git commit -m "feat: infer subway travel direction"
```

### Task 4: Implement Timetable and Delay Calculations

**Files:**

- Create: `core/domain/src/main/java/com/subwaybell/core/domain/session/TimetablePlanner.kt`
- Create: `core/domain/src/main/java/com/subwaybell/core/domain/session/DelayOffsetCalculator.kt`
- Test: `core/domain/src/test/java/com/subwaybell/core/domain/session/TimetablePlannerTest.kt`
- Test: `core/domain/src/test/java/com/subwaybell/core/domain/session/DelayOffsetCalculatorTest.kt`

- [ ] **Step 1: Write tests**

Cover:

- selecting `workday`, `weekend`, `holiday`
- auto calendar fallback
- station-to-station duration sum
- delay offset updates later station estimates

- [ ] **Step 2: Run tests and verify failure**

```powershell
.\gradlew :core:domain:testDebugUnitTest --tests "*TimetablePlannerTest" --tests "*DelayOffsetCalculatorTest"
```

Expected: fails because planners do not exist.

- [ ] **Step 3: Implement planner and calculator**

Keep these classes pure Kotlin.

- [ ] **Step 4: Run tests**

```powershell
.\gradlew :core:domain:testDebugUnitTest --tests "*TimetablePlannerTest" --tests "*DelayOffsetCalculatorTest"
```

Expected: pass.

- [ ] **Step 5: Commit**

```powershell
git add core/domain
git commit -m "feat: calculate timetable progress and delay offsets"
```

### Task 5: Implement Route Session Engine

**Files:**

- Create: `core/domain/src/main/java/com/subwaybell/core/domain/session/RouteSessionEngine.kt`
- Create: `core/domain/src/main/java/com/subwaybell/core/domain/session/RouteSessionState.kt`
- Create: `core/domain/src/main/java/com/subwaybell/core/domain/session/RouteSessionEvent.kt`
- Create: `core/domain/src/main/java/com/subwaybell/core/domain/session/RouteSessionEffect.kt`
- Test: `core/domain/src/test/java/com/subwaybell/core/domain/session/RouteSessionEngineTest.kt`

- [ ] **Step 1: Write state machine tests**

Cover:

- `StartRoute` moves `Idle` to `Preparing`
- `DataLoaded` moves `Preparing` to `Running`
- reaching advance station before transfer emits transfer alert
- reaching advance station before destination emits destination alert
- unavailable location falls back to timetable
- valid transfer window samples confirm transfer
- `Pause` moves `Running` to `Paused`
- `Resume` moves `Paused` to `Running`
- `DestinationReached` moves `Alerting` to `Completed`
- `FatalDataError` moves active sessions to `Error`
- `Stop` from `Paused` returns to `Idle`

- [ ] **Step 2: Run tests and verify failure**

```powershell
.\gradlew :core:domain:testDebugUnitTest --tests "*RouteSessionEngineTest"
```

Expected: fails because engine does not exist.

- [ ] **Step 3: Implement reducer-style engine**

Expose one main function:

```kotlin
fun reduce(
    state: RouteSessionState,
    event: RouteSessionEvent
): RouteSessionTransition
```

`RouteSessionTransition` contains `newState` and one-time `effects`.

The reducer must implement every state listed in the domain spec: `Idle`, `Preparing`, `Running`, `ApproachingTransfer`, `TransferWindow`, `TransferConfirmed`, `ApproachingDestination`, `Alerting`, `Completed`, `Paused`, and `Error`.

- [ ] **Step 4: Run tests**

```powershell
.\gradlew :core:domain:testDebugUnitTest --tests "*RouteSessionEngineTest"
```

Expected: pass.

- [ ] **Step 5: Commit**

```powershell
git add core/domain
git commit -m "feat: add route session state machine"
```

### Task 6: Implement JSON Import/Export

**Files:**

- Create: `core/data/src/main/java/com/subwaybell/core/data/json/SubwayBellArchive.kt`
- Create: `core/data/src/main/java/com/subwaybell/core/data/json/SubwayBellJsonCodec.kt`
- Create: `core/data/src/main/java/com/subwaybell/core/data/json/SubwayBellJsonValidator.kt`
- Test: `core/data/src/test/java/com/subwaybell/core/data/json/SubwayBellJsonCodecTest.kt`
- Test: `core/data/src/test/java/com/subwaybell/core/data/json/SubwayBellJsonValidatorTest.kt`

- [ ] **Step 1: Write codec round-trip tests**

Validate that archive JSON decodes and encodes without losing settings, station groups, lines, transfer relations, profiles, segments, and route presets.

- [ ] **Step 2: Write validator tests**

Cover:

- duplicate IDs fail
- unsupported or missing `schemaVersion` fails
- missing station reference fails
- invalid station order fails
- missing timetable profile fails
- timetable segments that do not connect ordered station paths fail
- valid archive passes

- [ ] **Step 3: Run tests and verify failure**

```powershell
.\gradlew :core:data:testDebugUnitTest --tests "*SubwayBellJson*"
```

Expected: fails because codec and validator do not exist.

- [ ] **Step 4: Implement codec and validator**

Use `kotlinx.serialization`. Include `schemaVersion = 1`.

- [ ] **Step 5: Run tests**

```powershell
.\gradlew :core:data:testDebugUnitTest --tests "*SubwayBellJson*"
```

Expected: pass.

- [ ] **Step 6: Commit**

```powershell
git add core/data
git commit -m "feat: add JSON import export model"
```

### Task 7: Implement Room Database and Repositories

**Files:**

- Create: `core/data/src/main/java/com/subwaybell/core/data/db/SubwayBellDatabase.kt`
- Create: `core/data/src/main/java/com/subwaybell/core/data/db/entity/*.kt`
- Create: `core/data/src/main/java/com/subwaybell/core/data/db/dao/*.kt`
- Create: `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayDataRepository.kt`
- Create: `core/data/src/main/java/com/subwaybell/core/data/repository/SettingsRepository.kt`
- Create: `core/data/src/main/java/com/subwaybell/core/data/repository/RoomDirectionOverrideRepository.kt`
- Test: `core/data/src/androidTest/java/com/subwaybell/core/data/db/SubwayBellDatabaseTest.kt`
- Test: `core/data/src/test/java/com/subwaybell/core/data/repository/SettingsRepositoryTest.kt`

- [ ] **Step 1: Write DAO tests**

Cover inserting and reading:

- line with ordered stations
- station groups
- transfer relations
- timetable segments
- route preset with transfer station list
- direction override record

- [ ] **Step 2: Run tests and verify failure**

```powershell
.\gradlew :core:data:connectedDebugAndroidTest
```

Expected: fails because database does not exist.

- [ ] **Step 3: Implement entities, DAOs, and database**

Use Room migrations from version 1.

- [ ] **Step 4: Implement overwrite import transaction**

Repository method:

```kotlin
suspend fun overwriteFromArchive(archive: SubwayBellArchive): AppResult<Unit>
```

Must validate before deleting existing rows.

- [ ] **Step 5: Implement DataStore settings repository**

`SettingsRepository` must persist:

- `ReminderSettings`
- `LastUsedRouteId`
- `ManualCalendarOverride`

Add tests that update each value and verify a new repository instance can read the stored value.

- [ ] **Step 6: Implement direction override persistence**

`RoomDirectionOverrideRepository` must satisfy the domain contract from Task 3 and persist the user's branch/loop confirmation choices.

- [ ] **Step 7: Run tests**

```powershell
.\gradlew :core:data:connectedDebugAndroidTest
```

Expected: pass on emulator or device.

- [ ] **Step 8: Commit**

```powershell
git add core/data
git commit -m "feat: persist subway data locally"
```

### Task 8: Implement Location and Alert Abstractions

**Files:**

- Create: `core/location/src/main/java/com/subwaybell/core/location/LocationClient.kt`
- Create: `core/location/src/main/java/com/subwaybell/core/location/FusedLocationClient.kt`
- Create: `core/alerts/src/main/java/com/subwaybell/core/alerts/AlertPlayer.kt`
- Create: `core/alerts/src/main/java/com/subwaybell/core/alerts/AndroidAlertPlayer.kt`
- Test: `core/domain/src/test/java/com/subwaybell/core/domain/session/LocationCorrectionTest.kt`

- [ ] **Step 1: Write domain tests for correction inputs**

Use fake locations to confirm transfer windows do not depend on Android APIs.

- [ ] **Step 2: Implement interfaces**

`LocationClient` exposes `Flow<LocationSample>`.

`AlertPlayer` exposes:

```kotlin
fun playTransferAlert(mode: AlertMode)
fun playDestinationAlert(mode: AlertMode)
fun stop()
```

- [ ] **Step 3: Implement Android adapters**

Use Fused Location Provider for location and Android vibrator/ringtone APIs for alerts.

- [ ] **Step 4: Run unit tests**

```powershell
.\gradlew testDebugUnitTest
```

Expected: pass.

- [ ] **Step 5: Commit**

```powershell
git add core/location core/alerts core/domain
git commit -m "feat: add location and alert adapters"
```

### Task 9: Implement Foreground Session Service

**Files:**

- Create: `feature/session/src/main/java/com/subwaybell/feature/session/RouteSessionService.kt`
- Create: `feature/session/src/main/java/com/subwaybell/feature/session/RouteSessionController.kt`
- Create: `feature/session/src/main/java/com/subwaybell/feature/session/SessionPermissionManager.kt`
- Modify: `app/src/main/AndroidManifest.xml`

- [ ] **Step 1: Add manifest permissions**

Add permissions for:

- precise location
- background location
- foreground service
- foreground service location
- notifications
- vibration
- optional exact alarm

- [ ] **Step 2: Implement runtime permission manager**

`SessionPermissionManager` must check and request:

- fine location
- background location
- notification permission
- foreground service location prerequisites
- battery optimization exemption guidance

If permissions are denied, route start must fail with a user-visible missing-permission state instead of silently starting a broken session.

- [ ] **Step 3: Implement permission fallback behavior**

Fallback rules:

- no fine location: do not enable location correction, continue timetable-only if user confirms
- no background location: require the app to start the foreground location service while visible
- no notifications: block session start because foreground service notification cannot be shown
- no exact alarm: continue with service tick and timetable fallback

- [ ] **Step 4: Implement service notification**

The foreground notification must show active route and next alert.

- [ ] **Step 5: Connect service to `RouteSessionEngine`**

The controller sends time ticks and location samples into the engine.

Current implementation note, 2026-05-27:

- Added `RouteSessionPlanner` and `SessionPlanFactory` so saved route presets can become runtime `RouteSessionPlan`s.
- `RouteSessionPlan` now carries `ReminderSettings`, selected `calendarProfileId`, and planned segments.
- Transfer planning supports single or multiple station-specific transfer nodes through `TransferRelation`, while still allowing same-ID simplified transfers.
- `RouteSessionService` now starts the controller, enters foreground mode, loads the route plan from local archive data, and reports data errors to the state machine.
- `SessionViewModel` and `SessionScreen` now expose the active phase, route data loading state, permission state, restart/pause/resume/stop controls, and service start from the selected `routeId`.
- Added transfer/destination-window location collection: `RouteSessionService` observes controller state, `SessionLocationCorrectionCoordinator` starts `LocationClient.locationUpdates()` only during correction windows, and `SessionLocationCorrectionMapper` converts raw GPS samples into transfer confirmation or destination completion signals.
- Added station-progress detection from location samples inside correction windows; matching a current-segment station updates `delayOffsetSeconds` from actual arrival time.
- Added `SessionProgressFormatter` so the foreground notification and session screen show the same active phase, current segment, next alert station, target station, and delay/early offset.
- Added runtime permission guidance on the session screen: missing required permissions and warnings now produce action buttons for required runtime permissions, background location, and battery optimization exemption.
- Still pending for this task: manual device smoke testing.

- [ ] **Step 6: Run build**

```powershell
.\gradlew :app:assembleDebug
```

Expected: pass.

- [ ] **Step 7: Manual device smoke test**

Start service from a debug action and verify:

- runtime permission prompts appear
- denied permissions produce clear fallback/blocking states
- foreground notification appears after required permissions are granted

- [ ] **Step 8: Commit**

```powershell
git add app feature/session
git commit -m "feat: run commute sessions in foreground service"
```

### Task 10: Implement Compose Navigation and App Shell

**Files:**

- Create: `app/src/main/java/com/subwaybell/app/navigation/SubwayBellNavHost.kt`
- Create: `core/ui/src/main/java/com/subwaybell/core/ui/theme/SubwayBellTheme.kt`
- Modify: `app/src/main/java/com/subwaybell/app/MainActivity.kt`
- Create: feature entry composables in `feature/home`, `feature/editor`, `feature/settings`, `feature/session`

- [ ] **Step 1: Add navigation routes**

Routes:

- `home`
- `session`
- `editor/lines`
- `editor/line/{lineId}`
- `settings`

- [ ] **Step 2: Add placeholder screens**

Each placeholder screen should compile and show a title plus primary action.

- [ ] **Step 3: Run build**

```powershell
.\gradlew :app:assembleDebug
```

Expected: pass.

- [ ] **Step 4: Commit**

```powershell
git add app core/ui feature
git commit -m "feat: add Compose navigation shell"
```

### Task 11: Implement Home and Settings

**Files:**

- Create: `feature/home/src/main/java/com/subwaybell/feature/home/HomeViewModel.kt`
- Create: `feature/home/src/main/java/com/subwaybell/feature/home/HomeScreen.kt`
- Create: `feature/settings/src/main/java/com/subwaybell/feature/settings/SettingsViewModel.kt`
- Create: `feature/settings/src/main/java/com/subwaybell/feature/settings/SettingsScreen.kt`
- Create: `feature/home/src/test/java/com/subwaybell/feature/home/HomeViewModelTest.kt`

- [ ] **Step 1: Write ViewModel tests**

Cover:

- loading route presets
- changing selected preset
- starting route requires valid preset
- settings update persists globally

- [ ] **Step 2: Implement Home screen**

Show:

- current route preset
- quick switch
- start button
- next planned reminder summary
- settings/editor entry points
- route preset management entry point

- [ ] **Step 3: Implement Settings screen**

Settings:

- advance station count
- transfer alert mode
- destination alert mode
- calendar mode
- location correction toggles

- [ ] **Step 4: Run tests and build**

```powershell
.\gradlew testDebugUnitTest :app:assembleDebug
```

Expected: pass.

- [ ] **Step 5: Commit**

```powershell
git add feature/home feature/settings
git commit -m "feat: add home and settings flows"
```

### Task 12: Implement Route Preset Management

**Files:**

- Create: `feature/home/src/main/java/com/subwaybell/feature/home/RoutePresetListScreen.kt`
- Create: `feature/home/src/main/java/com/subwaybell/feature/home/RoutePresetEditorScreen.kt`
- Create: `feature/home/src/main/java/com/subwaybell/feature/home/RoutePresetEditorViewModel.kt`
- Create: `feature/home/src/test/java/com/subwaybell/feature/home/RoutePresetEditorViewModelTest.kt`
- Modify: `app/src/main/java/com/subwaybell/app/navigation/SubwayBellNavHost.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayDataRepository.kt`

- [ ] **Step 1: Write ViewModel tests**

Cover:

- create route preset with start, optional transfer station list, and destination
- edit route preset name and stations
- delete route preset
- reject route preset when start or destination is missing
- reject route preset when start and destination cannot be connected through known lines/transfers
- selecting a created preset updates `LastUsedRouteId`

- [ ] **Step 2: Add route preset navigation**

Routes:

- `routes`
- `routes/new`
- `routes/{routeId}/edit`

- [ ] **Step 3: Implement route preset list screen**

Show saved presets with:

- selected/current marker
- create button
- edit action
- delete action with confirmation

- [ ] **Step 4: Implement route preset editor**

Allow choosing:

- start station
- zero or more transfer stations
- destination station

Use station search from editor data and validate the route before saving.

- [ ] **Step 5: Run tests and build**

```powershell
.\gradlew testDebugUnitTest :app:assembleDebug
```

Expected: pass.

- [ ] **Step 6: Commit**

```powershell
git add app feature/home core/data
git commit -m "feat: manage route presets"
```

### Task 13: Implement Line Editor and Station Search

**Files:**

- Create: `feature/editor/src/main/java/com/subwaybell/feature/editor/LineListScreen.kt`
- Create: `feature/editor/src/main/java/com/subwaybell/feature/editor/LineEditorScreen.kt`
- Create: `feature/editor/src/main/java/com/subwaybell/feature/editor/LineEditorViewModel.kt`
- Create: `feature/editor/src/main/java/com/subwaybell/feature/editor/StationNodeRow.kt`
- Create: `feature/editor/src/main/java/com/subwaybell/feature/editor/StationSearchSheet.kt`
- Create: `feature/editor/src/test/java/com/subwaybell/feature/editor/LineEditorViewModelTest.kt`

- [ ] **Step 1: Write ViewModel tests**

Cover:

- add line
- delete line
- add station node
- delete station node
- reorder station nodes
- search station by name or alias
- editing station updates same screen state

- [ ] **Step 2: Implement line list**

Use a full-page list with search and add button.

- [ ] **Step 3: Implement line editor**

Show station nodes as ordered connected nodes. On mobile use vertical layout by default.

- [ ] **Step 4: Implement node editor panel**

Clicking a node edits:

- name
- aliases
- station group
- transfer flag
- location radius
- optional coordinates

- [ ] **Step 5: Run tests and build**

```powershell
.\gradlew testDebugUnitTest :app:assembleDebug
```

Expected: pass.

- [ ] **Step 6: Commit**

```powershell
git add feature/editor
git commit -m "feat: add graphical line editor"
```

### Task 14: Implement Import/Export UI

**Files:**

- Create: `feature/settings/src/main/java/com/subwaybell/feature/settings/DataImportExportScreen.kt`
- Modify: `feature/settings/src/main/java/com/subwaybell/feature/settings/SettingsScreen.kt`
- Test: `feature/settings/src/test/java/com/subwaybell/feature/settings/DataImportExportViewModelTest.kt`

- [ ] **Step 1: Write tests**

Cover:

- valid JSON imports and overwrites
- invalid JSON is rejected
- failed import leaves existing data intact
- export returns current archive

- [ ] **Step 2: Implement import picker flow**

Use Android document picker for JSON files.

- [ ] **Step 3: Implement export flow**

Use Android create-document flow.

- [ ] **Step 4: Run tests and build**

```powershell
.\gradlew testDebugUnitTest :app:assembleDebug
```

Expected: pass.

- [ ] **Step 5: Commit**

```powershell
git add feature/settings core/data
git commit -m "feat: add JSON import and export UI"
```

### Task 15: Add Seed Data and End-to-End Smoke Test

**Files:**

- Create: `app/src/main/assets/seed/subway_seed.json`
- Create: `core/data/src/main/java/com/subwaybell/core/data/seed/SeedDataInstaller.kt`
- Create: `docs/manual-testing/subway-reminder-smoke-test.md`

- [ ] **Step 1: Create a small seed network**

Use 2-3 fake lines with transfer stations and workday/weekend profiles.

- [ ] **Step 2: Install seed data on first launch**

Only install when local database is empty.

- [ ] **Step 3: Write manual test checklist**

Checklist must verify:

- create/edit line
- search station
- create route preset
- start session
- transfer alert
- destination alert
- JSON export
- JSON overwrite import

- [ ] **Step 4: Run build and tests**

```powershell
.\gradlew testDebugUnitTest :app:assembleDebug
```

Expected: pass.

- [ ] **Step 5: Manual device test**

Install APK, grant permissions, run through the checklist.

- [ ] **Step 6: Commit**

```powershell
git add app core/data docs/manual-testing
git commit -m "test: add seed data and smoke checklist"
```

## 5. Verification Gate

Before declaring the app usable:

- [ ] `.\gradlew testDebugUnitTest` passes
- [ ] `.\gradlew :app:assembleDebug` passes
- [ ] Manual device smoke test passes
- [ ] Route direction inference works for forward/backward
- [ ] Workday/weekend/holiday profile selection works
- [ ] Transfer alert fires based on advance station count
- [ ] Destination alert fires based on advance station count
- [ ] Transfer correction does not block when location is unavailable
- [ ] JSON import overwrites valid data and rejects invalid data

## 6. Notes for Implementation

- Keep `core/domain` Android-free.
- Keep location and alert integrations behind interfaces.
- Do not let Compose screens directly call DAOs.
- Treat JSON as archive/import/export format only; Room remains the local source of truth.
- Because this is currently self-use only, prioritize correctness and permission clarity over store policy polish.
