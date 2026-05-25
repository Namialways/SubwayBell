# Subway Line Editor Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the mobile line/station editor so I can create, edit, reorder, search, and delete subway lines and their nodes from the app.

**Architecture:** Keep the editor split into three layers: `core/data` owns validation and safe Room writes, `feature/editor` owns repository contracts plus ViewModels, and Compose screens only render state and emit events. The line save path must preserve existing station identities, avoid `REPLACE`-based cascade deletes, and treat station groups as a separate lookup/create concern. Branch topology stays frozen in v1; the editor is a sequential node editor with layout metadata, not a freeform graph canvas.

**Tech Stack:** Kotlin, Jetpack Compose, MVVM, Hilt, Room, Coroutines/Flow, Navigation Compose, JUnit, kotlinx.coroutines.test, AndroidTest.

---

## Scope

This plan covers:
- line list and line editor screens
- station/node search and selection
- safe line-scoped persistence
- station-group lookup and create-on-miss behavior
- dirty-state confirmation for destructive navigation
- tests for validator, repository, and ViewModels

This plan does not cover:
- JSON import/export UI
- timetable editor UI
- branch topology editing
- drag-and-drop graph canvas

## Current Files To Reuse

- `app/src/main/java/com/subwaybell/app/navigation/SubwayBellNavHost.kt`
- `core/data/src/main/java/com/subwaybell/core/data/db/SubwayBellDao.kt`
- `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayDataRepository.kt`
- `feature/editor/src/main/java/com/subwaybell/feature/editor/LineListScreen.kt`
- `feature/editor/src/main/java/com/subwaybell/feature/editor/LineEditorScreen.kt`
- `feature/home/src/main/java/com/subwaybell/feature/home/HomeScreen.kt`

## Planned File Structure

```text
core/data/
  src/main/java/com/subwaybell/core/data/repository/LineEditorDraft.kt
  src/main/java/com/subwaybell/core/data/repository/LineEditorValidator.kt
  src/main/java/com/subwaybell/core/data/json/SubwayBellJsonValidator.kt
  src/main/java/com/subwaybell/core/data/repository/SubwayDataRepository.kt
  src/main/java/com/subwaybell/core/data/db/SubwayBellDao.kt
  src/test/java/com/subwaybell/core/data/repository/LineEditorValidatorTest.kt
  src/test/java/com/subwaybell/core/data/json/SubwayBellJsonValidatorTest.kt
  src/androidTest/java/com/subwaybell/core/data/repository/SubwayDataRepositoryLineEditorTest.kt
feature/editor/
  build.gradle.kts
  src/main/java/com/subwaybell/feature/editor/EditorModule.kt
  src/main/java/com/subwaybell/feature/editor/LineEditorRepository.kt
  src/main/java/com/subwaybell/feature/editor/LineListViewModel.kt
  src/main/java/com/subwaybell/feature/editor/LineEditorViewModel.kt
  src/main/java/com/subwaybell/feature/editor/LineListScreen.kt
  src/main/java/com/subwaybell/feature/editor/LineEditorScreen.kt
  src/test/java/com/subwaybell/feature/editor/LineListViewModelTest.kt
  src/test/java/com/subwaybell/feature/editor/LineEditorViewModelTest.kt
  src/test/java/com/subwaybell/feature/editor/LineEditorTestFixtures.kt
  src/androidTest/java/com/subwaybell/feature/editor/LineEditorScreenTest.kt
app/
  src/main/java/com/subwaybell/app/navigation/SubwayBellNavHost.kt
```

## Task 1: Add line-editor draft models and validation

**Files:**
- Create: `core/data/src/main/java/com/subwaybell/core/data/repository/LineEditorDraft.kt`
- Create: `core/data/src/main/java/com/subwaybell/core/data/repository/LineEditorValidator.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/json/SubwayBellJsonValidator.kt`
- Create: `core/data/src/test/java/com/subwaybell/core/data/repository/LineEditorValidatorTest.kt`
- Modify: `core/data/src/test/java/com/subwaybell/core/data/json/SubwayBellJsonValidatorTest.kt`

- [ ] **Step 1: Write the failing validator tests**

Cover:
- `branchType` is preserved/frozen, not user-editable
- `radiusMeters` must be positive
- `latitude` and `longitude` must either both be set or both be null
- node order must normalize cleanly to `1..n`
- duplicate `stationId` values are rejected

```kotlin
@Test
fun rejectsInvalidNodeRadiusAndCoordinates() {
    val draft = validLineDraft(
        stations = listOf(
            validStationNodeDraft(order = 1, radiusMeters = 0, latitude = 39.0, longitude = null),
            validStationNodeDraft(order = 2, stationId = "station-b"),
        ),
    )

    val errors = LineEditorValidator().validate(draft)

    assertTrue(errors.any { it.contains("radiusMeters") })
    assertTrue(errors.any { it.contains("coordinates") })
}
```

- [ ] **Step 2: Run the test and verify it fails**

Run:

```powershell
$env:JAVA_HOME='D:\JAVA\JDK17'; $env:Path="$env:JAVA_HOME\bin;$env:Path"; gradle :core:data:testDebugUnitTest --tests "*LineEditorValidatorTest" --quiet
```

Expected: compile/test failure because the validator does not exist yet.

- [ ] **Step 3: Implement the draft models and shared validator**

Add `LineDraft`, `StationNodeDraft`, `SaveLineResult`, `DeletionImpact`, and a validator that is shared by editor save and JSON import flows. `SubwayBellJsonValidator` should reuse the same line/station validation rules for order, duplicate station IDs, radius, coordinates, layout mode, and branch type.

- [ ] **Step 4: Re-run the validator test**

Run the same `gradle :core:data:testDebugUnitTest --tests "*LineEditorValidatorTest" --quiet` command.

Expected: pass.

- [ ] **Step 5: Commit**

```powershell
git add core/data
git commit -m "feat: add line editor validation"
```

## Task 2: Build a safe line-scoped Room write path

**Files:**
- Modify: `core/data/src/main/java/com/subwaybell/core/data/db/SubwayBellDao.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayDataRepository.kt`
- Create: `core/data/src/androidTest/java/com/subwaybell/core/data/repository/SubwayDataRepositoryLineEditorTest.kt`

- [ ] **Step 1: Write the failing integration tests**

Cover:
- saving a new line creates line, station groups, and stations
- reordering existing stations preserves station identity and existing dependent rows
- deleting a station returns `RequiresConfirmation(DeletionImpact)` before any cascade can run
- confirmed station deletion removes only the confirmed node and its expected dependents
- deleting a line returns an impact summary before confirmed cleanup

```kotlin
@Test
fun saveLineDraft_reordersStationsWithoutReplacingStationIds() = runBlocking {
    repository.replaceWithArchive(testArchiveWithRoutePreset())

    val result = repository.saveLineDraft(
        lineDraft("line-1", stationIds = listOf("station-b", "station-a")),
    )

    assertTrue(result is SaveLineResult.Success)
    assertEquals(listOf("station-b", "station-a"), repository.getLine("line-1")?.stations?.map { it.stationId })
    assertEquals("station-a", repository.getRoutePreset("route-1")?.startStationId)
}
```

- [ ] **Step 2: Run the integration test target and verify failure**

Run:

```powershell
$env:JAVA_HOME='D:\JAVA\JDK17'; $env:Path="$env:JAVA_HOME\bin;$env:Path"; gradle :core:data:connectedDebugAndroidTest --quiet
```

Expected: fail because the save-path APIs and impact checks do not exist yet.

- [ ] **Step 3: Implement the repository save path**

Add the line-scoped transaction using update-first behavior, not `REPLACE`, so existing station IDs survive reorder operations. Use temporary station orders to avoid the `(lineId, station_order)` unique index conflict.

DAO details:
- add impact count queries for route presets, route preset transfers, transfer relations, timetable segments, and direction overrides
- add `@Update` methods for `LineEntity`, `StationEntity`, and `StationGroupEntity`
- add insert methods for new rows without relying on `REPLACE` for editor saves
- add `updateStationOrder(stationId, stationOrder)` for the temporary-order phase
- add line-scoped delete helpers for confirmed deleted stations and confirmed deleted lines

Repository details:
- return `SaveLineResult.RequiresConfirmation(DeletionImpact)` when a draft deletes referenced stations or lines without confirmation
- only run destructive cleanup after the caller passes explicit confirmation
- run the impact checks again inside the write transaction before deleting

- [ ] **Step 4: Re-run the compile/test targets**

Run:

```powershell
$env:JAVA_HOME='D:\JAVA\JDK17'; $env:Path="$env:JAVA_HOME\bin;$env:Path"; gradle :core:data:testDebugUnitTest :core:data:connectedDebugAndroidTest --quiet
```

Expected: pass.

- [ ] **Step 5: Commit**

```powershell
git add core/data
git commit -m "feat: add safe line persistence"
```

## Task 3: Add the editor repository and ViewModels

**Files:**
- Modify: `feature/editor/build.gradle.kts`
- Create: `feature/editor/src/main/java/com/subwaybell/feature/editor/EditorModule.kt`
- Create: `feature/editor/src/main/java/com/subwaybell/feature/editor/LineEditorRepository.kt`
- Create: `feature/editor/src/main/java/com/subwaybell/feature/editor/LineListViewModel.kt`
- Create: `feature/editor/src/main/java/com/subwaybell/feature/editor/LineEditorViewModel.kt`
- Create: `feature/editor/src/test/java/com/subwaybell/feature/editor/LineListViewModelTest.kt`
- Create: `feature/editor/src/test/java/com/subwaybell/feature/editor/LineEditorViewModelTest.kt`
- Create: `feature/editor/src/test/java/com/subwaybell/feature/editor/LineEditorTestFixtures.kt`

- [ ] **Step 1: Add explicit module dependencies**

Add these dependencies before writing the ViewModel tests:
- `implementation(project(":core:domain"))`
- `implementation(project(":core:data"))`
- `implementation(libs.androidx.lifecycle.viewmodel.ktx)`
- `implementation(libs.androidx.lifecycle.viewmodel.compose)`
- `implementation(libs.androidx.hilt.navigation.compose)`
- `testImplementation(libs.junit)`
- `testImplementation(libs.kotlinx.coroutines.test)`

- [ ] **Step 2: Write the failing ViewModel tests**

Cover:
- line list loads lines from the repository
- editor loads an existing line into a draft
- editor can add/remove/reorder nodes without losing the current selection
- station search and station-group search both update result lists
- save clears the dirty flag and persists the draft
- branchType stays read-only in the editor state

```kotlin
@Test
fun loadsExistingLineIntoDraft() = runTest {
    val repository = FakeLineEditorRepository(lines = listOf(sampleLine()))

    val viewModel = LineEditorViewModel(
        savedStateHandle = SavedStateHandle(mapOf("lineId" to "line-1")),
        repository = repository,
    )
    advanceUntilIdle()

    assertEquals("line-1", viewModel.state.value.lineId)
    assertEquals(listOf("station-a", "station-b"), viewModel.state.value.nodes.map { it.stationId })
}
```

- [ ] **Step 3: Run the ViewModel tests and verify failure**

Run:

```powershell
$env:JAVA_HOME='D:\JAVA\JDK17'; $env:Path="$env:JAVA_HOME\bin;$env:Path"; gradle :feature:editor:testDebugUnitTest --tests "*Line*ViewModelTest" --quiet
```

Expected: fail because the repository and ViewModels do not exist yet.

- [ ] **Step 4: Implement the repository wrapper and ViewModels**

Bind `DefaultLineEditorRepository` to `SubwayDataRepository`, expose search helpers for stations and station groups, surface `RequiresConfirmation(DeletionImpact)` in state, and keep local draft state inside the ViewModels.

- [ ] **Step 5: Re-run the ViewModel tests**

Run the same `gradle :feature:editor:testDebugUnitTest --tests "*Line*ViewModelTest" --quiet` command.

Expected: pass.

- [ ] **Step 6: Commit**

```powershell
git add feature/editor
git commit -m "feat: add line editor viewmodels"
```

## Task 4: Replace placeholder screens with the real editor UI

**Files:**
- Modify: `feature/editor/src/main/java/com/subwaybell/feature/editor/LineListScreen.kt`
- Modify: `feature/editor/src/main/java/com/subwaybell/feature/editor/LineEditorScreen.kt`
- Create: `feature/editor/src/androidTest/java/com/subwaybell/feature/editor/LineEditorScreenTest.kt`
- Modify: `app/src/main/java/com/subwaybell/app/navigation/SubwayBellNavHost.kt`

- [ ] **Step 1: Add UI test dependencies**

Add AndroidTest dependencies needed for Compose UI tests if the module does not already have them:
- `androidTestImplementation(platform(libs.androidx.compose.bom))`
- `androidTestImplementation(libs.androidx.compose.ui.test.junit4)`
- `debugImplementation(libs.androidx.compose.ui.test.manifest)`

- [ ] **Step 2: Write failing Compose UI tests**

Cover:
- line list shows create/open/delete actions
- new line route opens an empty draft without using `"new"` as a fake `lineId`
- node detail stays visible on the same page when switching nodes
- dirty back/delete actions surface a confirmation state

Run:

```powershell
$env:JAVA_HOME='D:\JAVA\JDK17'; $env:Path="$env:JAVA_HOME\bin;$env:Path"; gradle :feature:editor:connectedDebugAndroidTest --quiet
```

Expected: fail because the real screens and test tags are not implemented yet.

- [ ] **Step 3: Implement the mobile-first screens**

Build:
- a compact line list page with create/open/delete actions
- a single-page line editor with metadata, ordered node list, search area, and node detail panel
- a read-only branchType badge
- unsaved-change confirmation on back/cutover/delete

- [ ] **Step 4: Wire navigation**

Keep the existing home entry point, but route the line list to the new editor flow. Add an explicit `LineNew` route instead of passing `"new"` through `lineEditor(lineId)`.

- [ ] **Step 5: Run the UI test and app build**

Run:

```powershell
$env:JAVA_HOME='D:\JAVA\JDK17'; $env:Path="$env:JAVA_HOME\bin;$env:Path"; gradle :feature:editor:connectedDebugAndroidTest :app:assembleDebug --quiet
```

Expected: pass.

- [ ] **Step 6: Commit**

```powershell
git add app feature/editor
git commit -m "feat: add subway line editor ui"
```

## Task 5: Final verification

**Files:**
- No new files expected

- [ ] **Step 1: Run the full relevant test slice**

Run:

```powershell
$env:JAVA_HOME='D:\JAVA\JDK17'; $env:Path="$env:JAVA_HOME\bin;$env:Path"; gradle testDebugUnitTest :core:data:connectedDebugAndroidTest :feature:editor:connectedDebugAndroidTest :app:assembleDebug --quiet
```

Expected: all green.
If no Android device/emulator is available, do not mark the plan complete; run the compile tasks as a temporary diagnostic only and record that runtime Room/UI tests remain unverified.

- [ ] **Step 2: Inspect the git diff**

Run:

```powershell
git status --short
```

Expected: only intentional changes, no accidental leftovers.

- [ ] **Step 3: Commit the final cleanup**

Only commit if Step 2 shows intentional remaining cleanup changes.

```powershell
git add .
git commit -m "feat: complete subway line editor"
```
