# Subway Archive JSON Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the app's single JSON archive contract round-trip `exportedAt` and `directionOverrides` correctly, and reject invalid archive graphs before they reach Room.

**Architecture:** Keep `SubwayBellArchive` as the one true archive schema. `SubwayArchiveMapper` stays the only bridge between Room/domain/archive shapes, while `SubwayBellJsonValidator` enforces cross-entity integrity that the serializer cannot see. The data layer should own all archive shape rules so settings screens and future import/export UI only call a repository API.

**Tech Stack:** Kotlin, kotlinx.serialization, Room, Coroutines/Flow, Hilt, JUnit, AndroidTest.

---

## Scope

This plan covers:
- archive DTO shape
- archive codec round-trip behavior
- shared archive validation
- Room/archive mapping for direction overrides
- repository round-trip tests for import/export
- import recovery marker design for the Room + DataStore split

This plan does not cover:
- settings screen import/export buttons
- file picker or share-sheet UI
- timetable editor UI

## Current Files To Reuse

- `core/data/src/main/java/com/subwaybell/core/data/json/SubwayBellArchive.kt`
- `core/data/src/main/java/com/subwaybell/core/data/json/SubwayBellJsonCodec.kt`
- `core/data/src/main/java/com/subwaybell/core/data/json/SubwayBellJsonValidator.kt`
- `core/data/src/main/java/com/subwaybell/core/data/db/SubwayBellDao.kt`
- `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayArchiveMapper.kt`
- `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayDataRepository.kt`
- `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayArchiveRepository.kt`
- `core/data/src/main/java/com/subwaybell/core/data/repository/SettingsRepository.kt`
- `app/src/main/java/com/subwaybell/app/MainActivity.kt`
- `core/data/src/test/java/com/subwaybell/core/data/json/TestArchiveFactory.kt`
- `core/data/src/test/java/com/subwaybell/core/data/json/SubwayBellJsonCodecTest.kt`
- `core/data/src/test/java/com/subwaybell/core/data/json/SubwayBellJsonValidatorTest.kt`
- `core/data/src/test/java/com/subwaybell/core/data/repository/SubwayArchiveMapperTest.kt`
- `core/data/src/androidTest/java/com/subwaybell/core/data/repository/SubwayDataRepositoryTest.kt`
- `core/data/src/androidTest/java/com/subwaybell/core/data/repository/SubwayArchiveRepositoryTest.kt`

## Planned File Structure

```text
core/data/
  src/main/java/com/subwaybell/core/data/json/SubwayBellArchive.kt
  src/main/java/com/subwaybell/core/data/json/SubwayBellJsonValidator.kt
  src/main/java/com/subwaybell/core/data/db/SubwayBellDao.kt
  src/main/java/com/subwaybell/core/data/repository/SubwayArchiveMapper.kt
  src/main/java/com/subwaybell/core/data/repository/SubwayDataRepository.kt
  src/main/java/com/subwaybell/core/data/repository/SubwayArchiveRepository.kt
  src/main/java/com/subwaybell/core/data/repository/SettingsRepository.kt
app/
  src/main/java/com/subwaybell/app/MainActivity.kt
  src/test/java/com/subwaybell/core/data/json/TestArchiveFactory.kt
  src/test/java/com/subwaybell/core/data/json/SubwayBellJsonCodecTest.kt
  src/test/java/com/subwaybell/core/data/json/SubwayBellJsonValidatorTest.kt
  src/test/java/com/subwaybell/core/data/repository/SubwayArchiveMapperTest.kt
  src/androidTest/java/com/subwaybell/core/data/repository/SubwayDataRepositoryTest.kt
  src/androidTest/java/com/subwaybell/core/data/repository/SubwayArchiveRepositoryTest.kt
```

## Task 1: Extend the archive contract and mapper

**Files:**
- Modify: `core/data/src/main/java/com/subwaybell/core/data/json/SubwayBellArchive.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayArchiveMapper.kt`
- Modify: `core/data/src/test/java/com/subwaybell/core/data/json/TestArchiveFactory.kt`
- Modify: `core/data/src/test/java/com/subwaybell/core/data/repository/SubwayArchiveMapperTest.kt`

- [ ] **Step 1: Write the failing round-trip tests**

Cover:
- `exportedAt` is preserved by codec round-trip
- `directionOverrides` is preserved by archive-to-entities-to-archive mapping
- new exports use `schemaVersion = 2`
- legacy `schemaVersion = 1` JSON that omits `directionOverrides` decodes with an empty list
- old fixture builders still produce a valid archive after the new field lands

Run:
`gradle :core:data:testDebugUnitTest --tests com.subwaybell.core.data.json.SubwayBellJsonCodecTest --tests com.subwaybell.core.data.repository.SubwayArchiveMapperTest`

Expected:
failures pointing at missing archive field / missing mapper support

- [ ] **Step 2: Implement the minimal archive shape changes**

Add the archive field, map `directionOverrides` through the entity bridge, export new archives as `schemaVersion = 2`, and keep version 1 as a supported legacy import version.

- [ ] **Step 3: Rerun the unit tests**

Run:
`gradle :core:data:testDebugUnitTest --tests com.subwaybell.core.data.json.SubwayBellJsonCodecTest --tests com.subwaybell.core.data.repository.SubwayArchiveMapperTest`

Expected:
PASS

- [ ] **Step 4: Commit**

Use a focused message such as:
`feat: add archive direction override roundtrip`

## Task 2: Tighten archive validation

**Files:**
- Modify: `core/data/src/main/java/com/subwaybell/core/data/json/SubwayBellJsonValidator.kt`
- Modify: `core/data/src/test/java/com/subwaybell/core/data/json/SubwayBellJsonValidatorTest.kt`

- [ ] **Step 1: Write failing validation tests**

Cover:
- a direction override that points at a missing line or station is rejected
- a direction override whose endpoints do not belong to the declared line is rejected
- an invalid `selectedDirection` is rejected
- duplicate direction override keys are rejected

Run:
`gradle :core:data:testDebugUnitTest --tests com.subwaybell.core.data.json.SubwayBellJsonValidatorTest`

Expected:
failures for the missing validator rules

- [ ] **Step 2: Implement the validator rules**

Enforce the archive graph rules directly in `SubwayBellJsonValidator`, including `directionOverrides` integrity and the existing timetable/line constraints already in the spec.

- [ ] **Step 3: Rerun the validation tests**

Run:
`gradle :core:data:testDebugUnitTest --tests com.subwaybell.core.data.json.SubwayBellJsonValidatorTest`

Expected:
PASS

- [ ] **Step 4: Commit**

Use a focused message such as:
`fix: validate archive direction overrides`

## Task 3: Verify repository import/export preserves the full archive

**Files:**
- Modify: `core/data/src/main/java/com/subwaybell/core/data/db/SubwayBellDao.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayDataRepository.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayArchiveRepository.kt`
- Modify: `core/data/src/androidTest/java/com/subwaybell/core/data/repository/SubwayDataRepositoryTest.kt`
- Modify: `core/data/src/androidTest/java/com/subwaybell/core/data/repository/SubwayArchiveRepositoryTest.kt`

- [ ] **Step 1: Write the failing repository tests**

Cover:
- importing an archive keeps `directionOverrides` available after export
- exporting a database snapshot preserves `exportedAt`
- repository import still persists reminder settings and line data together

Run:
`gradle :core:data:connectedDebugAndroidTest --tests com.subwaybell.core.data.repository.SubwayDataRepositoryTest --tests com.subwaybell.core.data.repository.SubwayArchiveRepositoryTest`

Expected:
failures where the archive shape is still incomplete

- [ ] **Step 2: Implement the repository wiring**

Keep `SubwayArchiveRepository` as the public import/export façade and ensure `SubwayDataRepository.exportArchive`, `replaceWithArchive`, and `SubwayBellDao.replaceSubwayData` all flow through the same archive contract.

- [ ] **Step 3: Rerun the Android tests**

Run:
`gradle :core:data:connectedDebugAndroidTest --tests com.subwaybell.core.data.repository.SubwayDataRepositoryTest --tests com.subwaybell.core.data.repository.SubwayArchiveRepositoryTest`

Expected:
PASS on a connected device/emulator

- [ ] **Step 4: Commit**

Use a focused message such as:
`feat: round-trip subway archive export`

## Task 4: Add import recovery marker before exposing UI import

**Files:**
- Modify: `core/data/src/main/java/com/subwaybell/core/data/repository/SettingsRepository.kt`
- Modify: `core/data/src/main/java/com/subwaybell/core/data/repository/SubwayArchiveRepository.kt`
- Modify: `app/src/main/java/com/subwaybell/app/MainActivity.kt`
- Modify: `core/data/src/test/java/com/subwaybell/core/data/repository/SettingsRepositoryTest.kt`
- Modify: `core/data/src/androidTest/java/com/subwaybell/core/data/repository/SubwayArchiveRepositoryTest.kt`

- [ ] **Step 1: Write failing recovery tests**

Cover:
- an import stores a pending archive marker before mutating Room
- the pending marker is cleared only after Room data and settings have both been written
- a recovery call can reapply the pending archive and clear the marker

Run:
`gradle :core:data:testDebugUnitTest --tests com.subwaybell.core.data.repository.SettingsRepositoryTest`

Expected:
failures for the missing pending marker API

- [ ] **Step 2: Implement the marker and repository recovery flow**

Store the encoded pending archive in DataStore before `replaceWithArchive`. Reapply it from `SubwayArchiveRepository.recoverPendingImportIfNeeded()` on app startup and before export. This is the recovery marker required because Room and DataStore cannot share one transaction.

- [ ] **Step 3: Rerun unit and Android compilation checks**

Run:
`gradle :core:data:testDebugUnitTest :core:data:compileDebugAndroidTestKotlin :app:compileDebugKotlin`

Expected:
PASS

- [ ] **Step 4: Commit**

Use a focused message such as:
`feat: add archive import recovery marker`

## Review Checklist

Before handoff:
- archive codec round-trip includes `exportedAt`
- new archive export uses `schemaVersion = 2`, while version 1 import remains supported
- validator rejects dangling `directionOverrides`
- validator rejects invalid `selectedDirection`
- repository export/import still passes settings and line data tests
- import recovery marker exists before import/export UI is exposed
- no unrelated UI work sneaks into this slice
