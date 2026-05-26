# Subway Timetable Editor Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add a timetable editor inside the existing editor surface so I can switch lines, edit timetable profiles, and adjust segment durations with shared validation and safe Room persistence.

**Architecture:** Keep the timetable editor inside `feature/editor` instead of introducing a new top-level feature. `feature/editor` owns the Compose surface, line/profile/segment selection state, and navigation entry; `core/data` owns the timetable draft model, shared validator, and atomic Room write path; `core/domain` keeps runtime profile selection in `TimetablePlanner` unchanged. The editor saves a full timetable snapshot for the currently selected line, but the screen must also load the available lines and allow line switching from the top bar with unsaved-change protection.

**Tech Stack:** Kotlin, Jetpack Compose, MVVM, Hilt, Room, Coroutines/Flow, Navigation Compose, JUnit, AndroidX Test, kotlinx.coroutines.test.

---

## Scope

This plan covers:
- timetable editor screen and ViewModel
- shared timetable draft and validation rules
- safe Room load/save path for timetable profiles and segments
- navigation entry from the existing line editor and in-screen line switching
- unit and Android tests for validator, repository, ViewModel, and Compose UI

This plan does not cover:
- runtime session logic changes
- JSON import/export UI
- line editor redesign
- cloud sync or versioning

## Current Files To Reuse

- `feature/editor/src/main/java/com/subwaybell/feature/editor/LineEditorScreen.kt`
- `feature/editor/src/main/java/com/subwaybell/feature/editor/LineEditorRepository.kt`
- `feature/editor/src/main/java/com/subwaybell/feature/editor/EditorModule.kt`
- `feature/editor/src/androidTest/java/com/subwaybell/feature/editor/LineEditorScreenTest.kt`
- `app/src/main/java/com/subwaybell/app/navigation/SubwayBellNavHost.kt`
- `core/data/src/main/java/com/subwaybell/core/data/db/SubwayBellDao.kt`
- `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayDataRepository.kt`
- `core/data/src/main/java/com/subwaybell/core/data/json/SubwayBellJsonValidator.kt`
- `core/domain/src/main/java/com/subwaybell/core/domain/session/TimetablePlanner.kt`
- `core/domain/src/test/java/com/subwaybell/core/domain/session/TimetablePlannerTest.kt`
- `core/data/src/test/java/com/subwaybell/core/data/json/SubwayBellJsonValidatorTest.kt`
- `core/data/src/androidTest/java/com/subwaybell/core/data/repository/SubwayDataRepositoryLineEditorTest.kt`

## Planned File Structure

```text
core/data/
  src/main/java/com/subwaybell/core/data/repository/TimetableEditorDraft.kt
  src/main/java/com/subwaybell/core/data/repository/TimetableEditorValidator.kt
  src/main/java/com/subwaybell/core/data/db/SubwayBellDao.kt
  src/main/java/com/subwaybell/core/data/repository/SubwayDataRepository.kt
  src/main/java/com/subwaybell/core/data/json/SubwayBellJsonValidator.kt
  src/test/java/com/subwaybell/core/data/repository/TimetableEditorValidatorTest.kt
  src/androidTest/java/com/subwaybell/core/data/repository/SubwayDataRepositoryTimetableEditorTest.kt
feature/editor/
  src/main/java/com/subwaybell/feature/editor/TimetableEditorModels.kt
  src/main/java/com/subwaybell/feature/editor/TimetableEditorRepository.kt
  src/main/java/com/subwaybell/feature/editor/TimetableEditorViewModel.kt
  src/main/java/com/subwaybell/feature/editor/TimetableEditorScreen.kt
  src/main/java/com/subwaybell/feature/editor/EditorModule.kt
  src/main/java/com/subwaybell/feature/editor/LineEditorScreen.kt
  src/test/java/com/subwaybell/feature/editor/TimetableEditorViewModelTest.kt
  src/test/java/com/subwaybell/feature/editor/TimetableEditorTestFixtures.kt
  src/androidTest/java/com/subwaybell/feature/editor/TimetableEditorScreenTest.kt
  src/androidTest/java/com/subwaybell/feature/editor/LineEditorScreenTest.kt
app/
  src/main/java/com/subwaybell/app/navigation/SubwayBellNavHost.kt
```

## Task 1: Add shared timetable draft and validation

**Files:**
- Create: `core/data/src/main/java/com/subwaybell/core/data/repository/TimetableEditorDraft.kt`
- Create: `core/data/src/main/java/com/subwaybell/core/data/repository/TimetableEditorValidator.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/json/SubwayBellJsonValidator.kt`
- Create: `core/data/src/test/java/com/subwaybell/core/data/repository/TimetableEditorValidatorTest.kt`
- Modify: `core/data/src/test/java/com/subwaybell/core/data/json/SubwayBellJsonValidatorTest.kt`

- [ ] **Step 1: Write the failing validation tests**

Cover:
- duplicate profile IDs are rejected
- duplicate segment IDs are rejected
- invalid timetable rule types are rejected
- `weekday` and `workday` are accepted as the same workday semantic while the normalized draft keeps the stable stored value
- missing line/profile/station references are rejected
- non-positive segment durations are rejected
- forward and backward segment connectivity is validated against the current line station order
- circular line segment continuity must close back to the start station
- stable rule types `weekday`, `weekend`, `holiday`, and `special` round-trip without changing stored values

Run:
`gradle :core:data:testDebugUnitTest --tests com.subwaybell.core.data.repository.TimetableEditorValidatorTest --tests com.subwaybell.core.data.json.SubwayBellJsonValidatorTest --quiet`

Expected:
failures for the missing timetable validator rules

- [ ] **Step 2: Implement the shared validator**

Add a draft model that can be reused by both the editor save path and the JSON archive validator. `TimetableEditorDraft.kt` should contain `TimetableEditorDraft`, `TimetableProfileDraft`, `TimetableSegmentDraft`, `TimetableRuleType`, and a small save result type such as `SaveTimetableResult` so validation errors can be returned to callers without losing structured error messages. Keep the validator line-aware so it can check segment continuity against the current station order, normalize `weekday` / `workday` aliases through the same rule-type mapper used by JSON import and UI labels, and make `SubwayBellJsonValidator` delegate timetable-specific checks to the same logic instead of duplicating rules.

- [ ] **Step 3: Rerun the unit tests**

Run the same `gradle :core:data:testDebugUnitTest --tests com.subwaybell.core.data.repository.TimetableEditorValidatorTest --tests com.subwaybell.core.data.json.SubwayBellJsonValidatorTest --quiet` command.

Expected:
PASS

- [ ] **Step 4: Commit**

Use a focused message such as:
`feat: add timetable draft validation`

## Task 2: Add a safe Room load/save path for timetable data

**Files:**
- Modify: `core/data/src/main/java/com/subwaybell/core/data/db/SubwayBellDao.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayDataRepository.kt`
- Create: `core/data/src/androidTest/java/com/subwaybell/core/data/repository/SubwayDataRepositoryTimetableEditorTest.kt`

- [ ] **Step 1: Write the failing Android repository tests**

Cover:
- loading a timetable draft returns the expected profiles and line segments
- saving a timetable draft updates profile metadata and segment durations without replacing unrelated rows
- saving an invalid draft returns a validation failure and does not partially update Room
- removing a profile or segment only affects the selected line
- unreferenced profiles are cleaned up only after the new snapshot is written
- exporting the archive after a save still round-trips the same timetable graph

Run:
`gradle :core:data:connectedDebugAndroidTest --quiet`

Expected:
failures because the timetable save path and safe DAO helpers do not exist yet

- [ ] **Step 2: Implement the DAO helpers and repository transaction**

Add the timetable-specific DAO helpers needed for a safe update-first path:
- line-scoped timetable segment reads
- insert-ignore plus update methods for timetable profiles and segments
- delete helpers for stale segment/profile rows
- a profile reference-count query so orphaned rows can be removed safely

Then implement the repository transaction so it:
- validates the line-specific timetable draft before writing
- returns a structured failure result when validation fails
- updates existing rows instead of using `REPLACE`
- deletes stale segments for the current line only
- removes profile rows only when no remaining segments reference them
- leaves other lines untouched

- [ ] **Step 3: Rerun the Android tests**

Run the same `gradle :core:data:connectedDebugAndroidTest --quiet` command.

Expected:
PASS on a connected device or emulator

- [ ] **Step 4: Commit**

Use a focused message such as:
`feat: add safe timetable persistence`

## Task 3: Build the timetable editor surface and navigation entry

**Files:**
- Create: `feature/editor/src/main/java/com/subwaybell/feature/editor/TimetableEditorModels.kt`
- Create: `feature/editor/src/main/java/com/subwaybell/feature/editor/TimetableEditorRepository.kt`
- Create: `feature/editor/src/main/java/com/subwaybell/feature/editor/TimetableEditorViewModel.kt`
- Create: `feature/editor/src/main/java/com/subwaybell/feature/editor/TimetableEditorScreen.kt`
- Modify: `feature/editor/src/main/java/com/subwaybell/feature/editor/EditorModule.kt`
- Modify: `feature/editor/src/main/java/com/subwaybell/feature/editor/LineEditorScreen.kt`
- Modify: `app/src/main/java/com/subwaybell/app/navigation/SubwayBellNavHost.kt`
- Create: `feature/editor/src/test/java/com/subwaybell/feature/editor/TimetableEditorViewModelTest.kt`
- Create: `feature/editor/src/test/java/com/subwaybell/feature/editor/TimetableEditorTestFixtures.kt`
- Create: `feature/editor/src/androidTest/java/com/subwaybell/feature/editor/TimetableEditorScreenTest.kt`
- Modify: `feature/editor/src/androidTest/java/com/subwaybell/feature/editor/LineEditorScreenTest.kt`

- [ ] **Step 1: Write the failing ViewModel and Compose tests**

Cover:
- opening the timetable editor from the existing line editor passes the initial lineId through navigation
- the screen loads all editable lines and exposes a top-bar line selector
- switching lines reloads profiles and resets `selectedProfileId` / `selectedSegmentId`
- switching lines with unsaved changes shows a confirmation dialog before replacing the draft
- loading a line shows the current profile list and first segment selection
- editing profile name, rule type, and default flag marks the draft dirty
- adding, copying, and deleting profiles updates selection and protects against removing the last usable profile
- switching profiles resets `selectedSegmentId`
- switching profiles with unsaved changes shows a confirmation dialog before replacing the selected profile context
- adding a segment, inserting before/after the current segment, copying neighboring segment data, and deleting the current segment update the selected profile draft
- deleting or changing segment endpoints in a way that breaks continuity shows an impact warning before the destructive change is applied
- station search can locate an existing segment and can fill segment endpoints without leaving the editor page
- dirty back navigation shows a confirmation dialog
- save clears dirty state and sends the normalized draft to the repository
- mobile Compose layout keeps the profile header, segment list, detail panel, validation messages, and quick actions on one page
- wide Compose layout expands the same content into a two-column split view

Run:
`gradle :feature:editor:testDebugUnitTest --tests com.subwaybell.feature.editor.TimetableEditorViewModelTest --quiet`
and
`gradle :feature:editor:connectedDebugAndroidTest --quiet`

Expected:
failures because the timetable feature surface does not exist yet

- [ ] **Step 2: Implement the feature layer and route**

Add the timetable UI state, the feature-facing repository interface, the ViewModel, and the screen. `TimetableEditorRepository` should expose line loading, line-specific draft loading, station search, and save operations. `TimetableEditorUiState` should include line options, `selectedLineId`, profiles, `selectedProfileId`, `selectedSegmentId`, station search query/results, dirty state, save status, pending switch confirmation, continuity impact warning, and error text. Bind the repository in `EditorModule`, add a timetable action to the line editor, and register the new route in `SubwayBellNavHost`. The route may accept an optional initial `lineId`, but the screen itself must load all lines and keep a top-bar line selector so it is not locked to the entry line.

The visible editor surface must include:
- top bar with line selector, profile selector, search, save, and more actions
- profile header with editable name, rule type control, default toggle, add/copy/delete profile actions
- segment list with current selection and validation markers
- detail panel with from/to station selectors, direction, duration editor, and station search completion
- search results that either jump to the matching segment or apply a station as the active endpoint, depending on the current edit context
- quick actions for add segment, insert before/after, copy previous/next, and delete current segment
- validation and continuity-impact messages that do not navigate away from the page

Use a mobile-first single-page layout that collapses to one column and expands to a split view when width allows.

- [ ] **Step 3: Rerun the feature tests and app compile**

Run:
`gradle :feature:editor:testDebugUnitTest :feature:editor:connectedDebugAndroidTest :app:compileDebugKotlin --quiet`

Expected:
PASS

- [ ] **Step 4: Commit**

Use a focused message such as:
`feat: add timetable editor ui`
