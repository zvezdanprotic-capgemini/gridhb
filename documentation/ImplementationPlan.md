# Phased Implementation Plan

**Inputs:** [Business requirements](./BusinessRequirements.md), [architecture design](./ArchitectureDesign.md), and [test cases](./TestCases.md)  
**Status:** The functional application is implemented and usable as the owner-selected test APK. Android 12 emulator verification includes storage, capture, charts, pinch/cluster selection, editing/deletion and real file-picker backup/restore. The owner deferred permanent release signing and will install the test APK using the new [README](../README.md). Physical-phone acceptance and the full designed test matrix are not declared passed.

### Current implementation status

The original checkboxes below represent the complete planned acceptance scope, including tests and owner participation, not just whether the feature exists. They are retained for the remaining acceptance work. Detailed implementation evidence is in [tasks-to-impl.yaml](./checkpoints/tasks-to-impl.yaml), and executed tests and remaining gaps are recorded in [TestCases.md](./TestCases.md).

| Scope | Current result |
|---|---|
| Foundation, Room, rules, saved forms and errors | Implemented; builds and automated checks pass. |
| Camera, private photos, retake/removal and cleanup | Implemented; emulator capture, reduction, preservation and lifecycle tests pass. Physical camera checks remain. |
| Both charts, zero/future dates, timeline, pinch, clusters, details and entry management | Implemented; unit and emulator journey checks pass. |
| Backup/restore, validation, atomic replacement and failure preservation | Implemented; storage tests and actual Android file-picker roundtrip pass. |
| Installation and transfer documentation | Implemented in the root README and Installation guide. Synthetic ADB transfer was checked with matching hashes. |
| Test creation | Runnable grouped suites cover core normal, edge and failure paths. They do not execute every designed scenario in the original matrix. |
| Permanent signing and physical-phone release gate | Deferred by the owner in favor of the installable test APK; not passed. |

File consolidation avoids duplicated form and service logic: see the architecture's implementation-alignment section. Test case IDs are preserved in consolidated test methods rather than one test file per proposed filename.

## Summary

Build a single offline-first Android application for the owner's Android 12 phone. Prepare the tooling, then implement and verify the data foundations, the data-entry journeys, photo capture, the dashboards and day view, entry management with the **End heartburn** shortcut, and backup and restore. Finish with privacy verification and a signed APK installed on the phone.

Each phase has a gate: it is not complete until its tasks and the test cases listed for it pass. The phase order is a dependency order, not a calendar estimate.

## Technical context and constraints

- Kotlin, Jetpack Compose, Material components, Room, CameraX and kotlinx.serialization for the backup format; one Android app module; manual wiring through an application container.
- Minimum Android 12 / API 31; compatible stable build tools, target SDK and dependencies are chosen and pinned in T003.
- Release application ID `com.antihb`; debug builds and automated tests use `com.antihb.debug`. The ID never changes after the first release.
- Local Room database and app-private photo files; no account, internet permission, server or cloud. The only export is a backup file the owner creates.
- Event times are stored as instants truncated to the minute and are displayed and grouped in the phone's current local time zone.
- The release APK is signed with an owner-controlled key. Signing keys, passwords, backup files and personal health records never enter source control.
- Final acceptance requires the owner's phone and cooperation for installation, signing and the USB copy of a backup file.

## Constitution check and guidelines

No project constitution or existing application code was supplied. The constraints above and the three input documents govern this greenfield plan. The available migration guidelines concern other technologies and do not apply to a new native Android app.

## Implementation steps and tasks

Paths are relative to the project root. Story labels refer to the user journeys in the business requirements: US1 food and drink, US2 heartburn, US3 dashboards, US4 managing entries, US5 backup and restore. Tasks shared between journeys carry no story label.

Test tasks create runnable tests from [TestCases.md](./TestCases.md); they do not merely execute a checklist. Create the automated cases with their feature, run the relevant suite before closing the task, and keep the case IDs in test names. Device cases are acceptance procedures. All tests use synthetic data, isolated storage and the fixed clock and time zone of the test container.

### Phase 1 — Tooling, project foundation and navigation

**1.1 — Prepare tooling and repository** (REQ-022, REQ-023): make the build and test environment available and keep secrets out of version control.  
**1.2 — Initialize the Android project** (REQ-022, REQ-023): scaffold one app module, pin the tooling, and establish the offline and privacy configuration and the wiring used by tests.  
**1.3 — Build the navigation shell** (REQ-001, REQ-002, REQ-035, REQ-036): provide the home screen and the routes, in English with the fixed formats.

- [ ] T001 [Plan:1.1] Verify or install the Android SDK command-line tools, platform tools (`adb`), the API 31 platform and an Android 12 emulator image; record the SDK location in `local.properties`; confirm that the emulator starts and, with the owner, that the phone is reachable through `adb`.
- [x] T002 [Plan:1.1] Initialize a Git repository and create `.gitignore` excluding `local.properties`, build output, `*.jks`, `*.keystore`, signing property files and `antihb-backup-*.zip`.
- [x] T003 [Plan:1.2] Scaffold `settings.gradle.kts`, the root `build.gradle.kts`, `gradle/libs.versions.toml`, `gradle/wrapper/` and `app/build.gradle.kts` with pinned versions of Kotlin, Compose, Room, CameraX and kotlinx.serialization; set minimum API 31, application ID `com.antihb` and the debug `applicationIdSuffix` `.debug`; enable Room schema export to `app/schemas/`; configure JUnit, AndroidX instrumentation, Compose interface testing and lint.
- [x] T004 [Plan:1.2] Configure `app/src/main/AndroidManifest.xml` and `app/src/main/res/xml/` without internet access and with app data excluded from cloud backup and device-to-device transfer; verify the merged debug manifest.
- [ ] T005 [Plan:1.2] Create `app/src/main/java/com/antihb/AppContainer.kt` providing the clock, time-zone provider and, as they are added, the database, repository, photo store, backup service and time change monitor behind interfaces; create `app/src/androidTest/java/com/antihb/testing/TestAppContainer.kt` with isolated storage, a fixed clock and time zone and failing variants; create the DS1 and DS2 datasets in `app/src/sharedTest/java/com/antihb/testing/Datasets.kt`, shared by the unit and instrumented source sets.
- [ ] T006 [Plan:1.3] Create `app/src/main/java/com/antihb/MainActivity.kt`, `app/src/main/java/com/antihb/ui/navigation/AppNavigation.kt` and `app/src/main/java/com/antihb/ui/home/HomeScreen.kt` with Add data in the top half, Dashboard, Backup and restore, the add-data choices and placeholder routes; put all text in `app/src/main/res/values/strings.xml`; apply the fixed English day-month-year locale; create `app/src/androidTest/java/com/antihb/ui/navigation/HomeNavigationTest.kt` for UI01.

**Gate:** The debug build installs and opens on Android 12 beside any release build; UI01 passes; the merged debug manifest has no internet permission and carries the backup rules.

### Phase 2 — Local data and time foundations

**2.1 — Model and validate entries** (REQ-003, REQ-004, REQ-006, REQ-007, REQ-009, REQ-022, REQ-027).  
**2.2 — Persist and retrieve data** (REQ-010, REQ-011, REQ-022, REQ-025, REQ-027).  
**2.3 — Define time, calendar and format rules** (REQ-008, REQ-009, REQ-015, REQ-018, REQ-019, REQ-024, REQ-035).

- [ ] T007 [Plan:2.1] Create `app/src/main/java/com/antihb/data/db/EntryEntities.kt` and `AppDatabase.kt` with the consumption and heartburn tables, stable IDs, minute-precision UTC instants, nullable end and photo fields and constraints; commit the exported version 1 schema in `app/schemas/`.
- [x] T008 [Plan:2.1] Implement create and edit validation in `app/src/main/java/com/antihb/domain/EntryValidation.kt`: trimming, non-blank description, the 200, 100 and 1,000 character limits, required times, severity 1–10 and end not before start; implement the one-attack rule in `app/src/main/java/com/antihb/domain/AttackOverlapRule.kt`.
- [ ] T009 [Plan:2.2] Implement `app/src/main/java/com/antihb/data/db/EntryDao.kt` and `app/src/main/java/com/antihb/data/EntryRepository.kt` with observable create, read, update and delete, explicit errors, and the one-attack rule checked inside the save transaction; forbid destructive migrations.
- [x] T010 [Plan:2.3] Implement `app/src/main/java/com/antihb/domain/CalendarRules.kt` with minute truncation, Now, local-day boundaries and the standard resolution of skipped and repeated local times; implement the `dd.MM.yyyy` and `HH:mm` formats in `app/src/main/java/com/antihb/domain/DateTimeFormats.kt`.
- [ ] T011 [Plan:2.1,2.3] Create `app/src/test/java/com/antihb/domain/EntryValidationTest.kt` for U01–U08 and U22, `AttackOverlapRuleTest.kt` for U24–U25, `CalendarRulesTest.kt` for U09–U12, U19, U20 and U23, and `DateTimeFormatsTest.kt` for U26.
- [ ] T012 [Plan:2.2] Create `app/src/androidTest/java/com/antihb/data/EntryRepositoryTest.kt` for I01, I02, the database-only part of I08, the schema-file part of I09, and I11. Add the migration part of I09 with the first schema change.

**Gate:** The phase 2 cases pass: entries persist across reopening, invalid data and conflicting attacks are rejected, and the time rules hold for time-zone changes, clock changes, midnight, future times and same-minute attacks.

### Phase 3 — Record food, drinks and heartburn

**3.1 — Consumption entry** (REQ-003, REQ-004, REQ-008, REQ-025, REQ-029).  
**3.2 — Heartburn entry** (REQ-006, REQ-007, REQ-008, REQ-009, REQ-025, REQ-027, REQ-029).  
**3.3 — Date and time input** (REQ-008, REQ-024, REQ-035).

- [ ] T013 [US1] [Plan:3.1] Implement `app/src/main/java/com/antihb/ui/entry/ConsumptionForm.kt` and `ConsumptionViewModel.kt`: limited text fields with counters, state kept in saved state, errors shown and input preserved on a failed save, return to Home with a confirmation after saving, and a prompt before discarding unsaved input.
- [ ] T014 [US2] [Plan:3.2] Implement `app/src/main/java/com/antihb/ui/entry/HeartburnForm.kt` and `HeartburnViewModel.kt` with the same form behavior, an optional and clearable end, a 1–10 severity selector with nothing preselected, and the one-attack error.
- [ ] T015 [Plan:3.3] Implement `app/src/main/java/com/antihb/ui/entry/DateTimeInput.kt` with Now and date and time selection in day-month-year, 24-hour, Monday-first form; allow future times and show a notice when a skipped local time is adjusted.
- [ ] T016 [US1] [Plan:3.1] Connect the food and drink forms in `AppNavigation.kt`; create `app/src/androidTest/java/com/antihb/ui/entry/ConsumptionFormTest.kt` for UI02 and UI03.
- [ ] T017 [US2] [Plan:3.2] Connect the heartburn form in `AppNavigation.kt`; create `app/src/androidTest/java/com/antihb/ui/entry/HeartburnFormTest.kt` for UI04, UI05 and UI24.
- [ ] T018 [Plan:3.1,3.2,3.3] Create `app/src/androidTest/java/com/antihb/ui/entry/SharedFormBehaviourTest.kt` for UI07, UI18, UI19, UI27 and UI28. Until the details screen exists, verify saved values through the data layer.

**Gate:** The phase 3 cases pass: food, drink, completed and ongoing attacks can be saved and are stored correctly, verified through the data layer; invalid input is explained and not saved. Viewing saved entries arrives in phases 5 and 6.

### Phase 4 — Camera and private photos

**4.1 — Capture an optional image** (REQ-003, REQ-005, REQ-025).  
**4.2 — Manage the photo lifecycle** (REQ-005, REQ-010, REQ-011, REQ-022, REQ-025, REQ-028).

- [ ] T019 [US1] [Plan:4.1] Implement CameraX capture and on-demand permission handling in `app/src/main/java/com/antihb/ui/camera/CameraScreen.kt`; keep the form on cancellation or denial, explain a permanent denial with the route to the phone's settings, and explain capture failures.
- [ ] T020 [US1] [Plan:4.2] Implement `app/src/main/java/com/antihb/data/PhotoStore.kt`: temporary and final private files, reduction to at most 1,600 pixels with orientation kept, explicit read errors, deletion after the database commit, and the start-up cleanup of unreferenced and abandoned files; coordinate references in `EntryRepository.kt`.
- [ ] T021 [US1] [Plan:4.1,4.2] Connect capture, Retake and Remove to `ConsumptionForm.kt`; create `app/src/androidTest/java/com/antihb/data/PhotoStoreTest.kt` for I03–I07, the photo part of I08 and I12, and `app/src/androidTest/java/com/antihb/ui/camera/CameraFlowTest.kt` for UI22, UI36 and UI37. On the phone, perform D04 and the capture and persistence checks of D03.

**Gate:** The phase 4 cases pass: capture works on the phone, a photo survives a restart, canceling or denying capture keeps the form, and file failures are visible and destroy no saved data.

### Phase 5 — Dashboards and day view

**5.1 — Compute daily chart data** (REQ-012, REQ-013, REQ-014, REQ-015, REQ-016, REQ-021, REQ-024).  
**5.2 — Compute timeline data and layout** (REQ-017, REQ-018, REQ-019, REQ-024, REQ-031).  
**5.3 — Display the charts** (REQ-012, REQ-013, REQ-014, REQ-015, REQ-016, REQ-021, REQ-030, REQ-036).  
**5.4 — Display the day view** (REQ-017, REQ-018, REQ-019, REQ-031, REQ-032, REQ-036).  
**5.5 — Refresh on time changes** (REQ-019, REQ-024).

- [ ] T022 [US3] [Plan:5.1] Implement `app/src/main/java/com/antihb/domain/DashboardData.kt`: the date range with zero days, future dates and recorded end dates, counts for a requested window of dates, and attacks counted only on their start date.
- [ ] T023 [US3] [Plan:5.2] Implement `app/src/main/java/com/antihb/domain/TimelineData.kt` for the day's events, clipped intervals, same-minute points, ongoing intervals and future start markers, and `app/src/main/java/com/antihb/domain/TimelineLayout.kt` for zoom limits, marker positions, minimum touch targets and clusters.
- [ ] T024 [US3] [Plan:5.3] Implement `app/src/main/java/com/antihb/ui/dashboard/DashboardScreen.kt` and `DailyChart.kt`: the two cadence options, lazily rendered labeled bars with counts, selectable zero days, opening with today in view, the empty state, and selection of any bar opening its day.
- [ ] T025 [US3] [Plan:5.4] Implement `app/src/main/java/com/antihb/ui/dashboard/DayView.kt`, `DayTimeline.kt` and `DayEntryList.kt`: the date with previous and next controls, the pinch-zoomable scrolling timeline, the chooser for clustered entries, the entry list, labels for categories and screen-reader descriptions. Expose entry selection as a callback; phase 6 connects it to the details screen.
- [ ] T026 [US3] [Plan:5.5] Implement `app/src/main/java/com/antihb/data/TimeChangeMonitor.kt` reporting time-zone changes, clock changes, day rollover and a minute tick while a time-dependent screen is visible; recalculate the charts and day view from it.
- [ ] T027 [US3] [Plan:5.1,5.2] Create `app/src/test/java/com/antihb/domain/DashboardDataTest.kt` for U13–U15 and U21, `TimelineDataTest.kt` for U16–U18 and `TimelineLayoutTest.kt` for U28, using DS1 and DS2.
- [ ] T028 [US3] [Plan:5.3,5.4,5.5] Create `app/src/androidTest/java/com/antihb/ui/dashboard/DashboardTest.kt` for UI08–UI11 and `DayViewTest.kt` for UI12–UI14, UI20, UI21 and UI29–UI31. The assertions of UI12, UI14 and UI30 that open entry details are completed in phase 6.

**Gate:** The phase 5 cases pass: both charts open on today with the correct counts and open the correct day, including zero days; the day view shows every entry and interval, zooms within its limits and keeps every entry selectable.

### Phase 6 — Entry details, editing, deletion and the End heartburn shortcut

**6.1 — Show and manage entries** (REQ-010, REQ-011, REQ-020, REQ-025, REQ-028, REQ-029).  
**6.2 — Refresh dependent views** (REQ-010, REQ-011, REQ-020, REQ-022).  
**6.3 — End an ongoing attack from Home** (REQ-026).

- [ ] T029 [US4] [Plan:6.1] Implement `app/src/main/java/com/antihb/ui/entry/EntryDetails.kt` with all saved fields, the photo or its explicit error with Retake and Remove, edit access and the delete confirmation.
- [ ] T030 [US4] [Plan:6.1,6.2] Extend `ConsumptionViewModel.kt`, `HeartburnViewModel.kt` and `AppNavigation.kt` for prefilled edits, adding and clearing an end, retaking and removing a photo, return to the details after an edit and to the day view after a deletion; connect the timeline, chooser and entry-list selections to the details screen.
- [ ] T031 [US2] [Plan:6.3] Implement `app/src/main/java/com/antihb/domain/OngoingAttackRule.kt` and `app/src/main/java/com/antihb/ui/home/HomeViewModel.kt` so that Home shows End heartburn while an attack has started and has no end, opening its form with the end preset to the current minute; create `app/src/test/java/com/antihb/domain/OngoingAttackRuleTest.kt` for U27 and `app/src/androidTest/java/com/antihb/ui/home/EndHeartburnShortcutTest.kt` for UI25.
- [ ] T032 [US4] [Plan:6.1,6.2] Create `app/src/androidTest/java/com/antihb/ui/entry/EntryManagementTest.kt` for UI06, UI15–UI17, UI23, UI26 and UI35 and `app/src/androidTest/java/com/antihb/ui/PresentationTest.kt` for UI32; add I10 to `EntryRepositoryTest.kt`; complete the deferred detail assertions of UI02, UI04, UI07, UI12, UI14 and UI30 and the details check of D03.

**Gate:** The phase 6 cases pass: every entry opens its details; edits, photo changes and deletions update the charts and day view and persist; an ongoing attack can be ended from Home.

### Phase 7 — Backup and restore

**7.1 — Create a backup file** (REQ-023, REQ-025, REQ-033).  
**7.2 — Restore a backup file** (REQ-022, REQ-025, REQ-027, REQ-034).  
**7.3 — Backup and restore screen** (REQ-001, REQ-033, REQ-034).

- [ ] T033 [US5] [Plan:7.1] Implement `app/src/main/java/com/antihb/data/backup/BackupFormat.kt` with the versioned manifest and entries serialization, and `BackupWriter.kt` writing one archive from a database snapshot to the chosen destination, counting photos that could not be included and reporting write failures.
- [ ] T034 [US5] [Plan:7.2] Implement `app/src/main/java/com/antihb/data/backup/BackupReader.kt` and `RestoreService.kt`: staging, rejection of unreadable, incomplete, newer-version or invalid content, validation with the entry rules, photo copy, replacement of all entries in one transaction, and cleanup that leaves existing data untouched on failure.
- [ ] T035 [US5] [Plan:7.3] Implement `app/src/main/java/com/antihb/ui/backup/BackupScreen.kt` and `BackupViewModel.kt` using Android's file picker for the destination and the source, the unencrypted-file notice, the replace confirmation and the result messages; connect the route from Home in `AppNavigation.kt`.
- [ ] T036 [US5] [Plan:7.1,7.2] Create `app/src/test/java/com/antihb/data/backup/BackupFormatTest.kt` for U29 and U30 and `app/src/androidTest/java/com/antihb/data/backup/BackupRestoreTest.kt` for I13–I18.
- [ ] T037 [US5] [Plan:7.3] Create `app/src/androidTest/java/com/antihb/ui/backup/BackupScreenTest.kt` for UI33 and UI34, using a test destination and source in place of the system picker.

**Gate:** The phase 7 cases pass: a backup restores every entry and photo; a restore replaces existing data only after confirmation; invalid files and failures leave existing data unchanged.

### Phase 8 — Release, privacy and phone acceptance

**8.1 — Verify journeys and accessibility** (REQ-001, REQ-005, REQ-010, REQ-011, REQ-022, REQ-025, REQ-031, REQ-036).  
**8.2 — Verify privacy and backup controls** (REQ-022, REQ-023).  
**8.3 — Sign, install and document** (REQ-022, REQ-023, REQ-033, REQ-034).

- [ ] T038 [Plan:8.1] Run all unit, storage and interface tests, lint and the release build; execute D02 and D08 and repeat D03 and D04 on the Android 12 phone; execute D09 on an emulator. Record results using the evidence rules in `documentation/TestCases.md`.
- [ ] T039 [Plan:8.2] Execute D05 and D06: inspect the merged release manifest, the dependency list and `app/src/main/res/xml/`; test the cloud backup and device-to-device transfer exclusions; verify private photos and the absence of sensitive logs and network permissions. Report an environment that is not available as unverified.
- [ ] T040 [Plan:8.3] Write `documentation/Installation.md`: tooling, creating the release signing key with `keytool` and keeping it and its passwords outside the repository, building, installing with `adb install` or by copying the APK, updating in place, and creating, copying to and from the computer, and restoring a backup file, including the Mac file-transfer options.
- [ ] T041 [Plan:8.3] With the owner, create the release signing key outside the repository; build and sign the release APK; execute D01 and D07.
- [ ] T042 [Plan:8.3] Execute D10 with the owner, following `documentation/Installation.md`, and correct the guide where a step does not work as written.

**Gate:** All automated cases, lint and the release build pass; D01–D10 pass. The owner can install and use the signed APK offline, update it in place and restore a backup copied from the computer. A check that cannot be run because a phone, a second device, the signing key or a transfer tool is unavailable is recorded as a release blocker, not as passed.

## Project structure

```text
.gitignore
app/
  schemas/                # exported Room schemas, under version control
  src/main/AndroidManifest.xml
  src/main/java/com/antihb/
    AppContainer.kt       # wiring
    data/                 # Room, repository, photo store, time change monitor
    data/backup/          # backup format, writer, reader, restore
    domain/               # validation, attack rule, time, charts, timeline layout
    ui/                   # navigation, home, forms, camera, dashboards, backup
  src/main/res/values/    # English text
  src/main/res/xml/       # backup exclusions
  src/test/               # unit tests
  src/androidTest/        # storage and interface tests, test container
  src/sharedTest/         # datasets DS1 and DS2
documentation/
  BusinessRequirements.md
  ArchitectureDesign.md
  ImplementationPlan.md
  TestCases.md
  Installation.md         # created in phase 8
  checkpoints/            # traceability between requirements, plan items and tasks
```

## Verification and release criteria

The test strategy, datasets, expected results, phase gates and requirement-to-test coverage are in [TestCases.md](./TestCases.md). The table shows which task creates or executes each case.

| Cases | Owner task |
|---|---|
| UI01 | T006 |
| U01–U12, U19–U20, U22–U26 | T011 |
| I01–I02, database part of I08, I09, I11 | T012 |
| UI02–UI03 | T016; T032 completes the detail assertions of UI02 |
| UI04–UI05, UI24 | T017; T032 completes the detail assertions of UI04 |
| UI07, UI18–UI19, UI27–UI28 | T018; T032 completes the detail assertions of UI07 |
| I03–I07, photo part of I08, I12, UI22, UI36–UI37 | T021 |
| U13–U18, U21, U28 | T027 |
| UI08–UI14, UI20–UI21, UI29–UI31 | T028; T032 completes the detail assertions of UI12, UI14 and UI30 |
| U27, UI25 | T031 |
| I10, UI06, UI15–UI17, UI23, UI26, UI32, UI35 | T032 |
| U29–U30, I13–I18 | T036 |
| UI33–UI34 | T037 |
| D03–D04 | T021 for capture and persistence, T032 for the details check of D03, T038 for the repeat on the release build |
| D02, D08–D09 | T038 |
| D05–D06 | T039 |
| D01, D07 | T041 |
| D10 | T042 |

Emulator checks supplement but do not replace camera, installation, offline, update and backup acceptance on the owner's phone. Completion requires every requirement in the table below to be implemented and to have passing test evidence, with no privacy or data-loss failure. No backend, paid service or public hosting is required.

## Requirement mapping

The plan items are derived from the plan item headings above. Evidence paths are planned, not existing implementations.

| Requirement | Plan items | Planned implementation evidence |
|---|---|---|
| REQ-001 Home screen | 1.3, 7.3, 8.1 | `ui/home/HomeScreen.kt`, `ui/navigation/AppNavigation.kt` |
| REQ-002 Add-data choices | 1.3 | `ui/navigation/AppNavigation.kt` |
| REQ-003 Food and drink fields | 2.1, 3.1, 4.1 | `data/db/EntryEntities.kt`, `ui/entry/ConsumptionForm.kt` |
| REQ-004 Required food and drink fields | 2.1, 3.1 | `domain/EntryValidation.kt`, `ui/entry/ConsumptionForm.kt` |
| REQ-005 Camera photo | 4.1, 4.2, 8.1 | `ui/camera/CameraScreen.kt`, `data/PhotoStore.kt` |
| REQ-006 Heartburn fields | 2.1, 3.2 | `data/db/EntryEntities.kt`, `ui/entry/HeartburnForm.kt` |
| REQ-007 Severity and ongoing state | 2.1, 3.2 | `domain/EntryValidation.kt`, `ui/entry/HeartburnForm.kt` |
| REQ-008 Now, selected times, minute precision | 2.3, 3.1, 3.2, 3.3 | `domain/CalendarRules.kt`, `ui/entry/DateTimeInput.kt` |
| REQ-009 End validation | 2.1, 2.3, 3.2 | `domain/EntryValidation.kt`, `ui/entry/HeartburnForm.kt` |
| REQ-010 View and edit | 2.2, 4.2, 6.1, 6.2, 8.1 | `data/EntryRepository.kt`, `ui/entry/EntryDetails.kt`, entry view models |
| REQ-011 Confirmed deletion | 2.2, 4.2, 6.1, 6.2, 8.1 | `ui/entry/EntryDetails.kt`, `data/EntryRepository.kt` |
| REQ-012 Dashboard choices | 5.1, 5.3 | `ui/dashboard/DashboardScreen.kt` |
| REQ-013 Heartburn cadence | 5.1, 5.3 | `domain/DashboardData.kt`, `ui/dashboard/DailyChart.kt` |
| REQ-014 Hybrid cadence | 5.1, 5.3 | `domain/DashboardData.kt`, `ui/dashboard/DailyChart.kt` |
| REQ-015 Date range and zero days | 2.3, 5.1, 5.3 | `domain/DashboardData.kt`, `domain/CalendarRules.kt` |
| REQ-016 Selecting daily bars | 5.1, 5.3 | `ui/dashboard/DailyChart.kt` |
| REQ-017 Day timeline | 5.2, 5.4 | `domain/TimelineData.kt`, `ui/dashboard/DayTimeline.kt` |
| REQ-018 Overnight attacks | 2.3, 5.2, 5.4 | `domain/DashboardData.kt`, `domain/TimelineData.kt` |
| REQ-019 Ongoing attacks | 2.3, 5.2, 5.4, 5.5 | `domain/TimelineData.kt`, `data/TimeChangeMonitor.kt` |
| REQ-020 Entry details from the day view | 6.1, 6.2 | `ui/entry/EntryDetails.kt`, `ui/navigation/AppNavigation.kt` |
| REQ-021 Empty dashboard | 5.1, 5.3 | `ui/dashboard/DashboardScreen.kt` |
| REQ-022 Local persistence | 1.1, 1.2, 2.1, 2.2, 4.2, 6.2, 7.2, 8.1, 8.2, 8.3 | `data/db/AppDatabase.kt`, `data/PhotoStore.kt`, `app/schemas/` |
| REQ-023 Offline and privacy | 1.1, 1.2, 7.1, 8.2, 8.3 | `AndroidManifest.xml`, `res/xml/`, `data/backup/BackupWriter.kt` |
| REQ-024 Local time zone and clock changes | 2.3, 3.3, 5.1, 5.2, 5.5 | `domain/CalendarRules.kt`, `data/TimeChangeMonitor.kt` |
| REQ-025 Explicit failures | 2.2, 3.1, 3.2, 4.1, 4.2, 6.1, 7.1, 7.2, 8.1 | `data/EntryRepository.kt`, `data/PhotoStore.kt`, `data/backup/`, form view models |
| REQ-026 End heartburn shortcut | 6.3 | `domain/OngoingAttackRule.kt`, `ui/home/HomeViewModel.kt` |
| REQ-027 One attack at a time | 2.1, 2.2, 3.2, 7.2 | `domain/AttackOverlapRule.kt`, `data/EntryRepository.kt` |
| REQ-028 Retake and remove photos | 4.2, 6.1 | `data/PhotoStore.kt`, `ui/entry/ConsumptionForm.kt`, `ui/entry/EntryDetails.kt` |
| REQ-029 After saving and unsaved input | 3.1, 3.2, 6.1 | entry forms and view models, `ui/navigation/AppNavigation.kt` |
| REQ-030 Chart opens on today | 5.3 | `ui/dashboard/DailyChart.kt` |
| REQ-031 Timeline zoom and selection | 5.2, 5.4, 8.1 | `domain/TimelineLayout.kt`, `ui/dashboard/DayTimeline.kt`, `ui/dashboard/DayEntryList.kt` |
| REQ-032 Day navigation | 5.4 | `ui/dashboard/DayView.kt` |
| REQ-033 Create backup | 7.1, 7.3, 8.3 | `data/backup/BackupWriter.kt`, `ui/backup/BackupScreen.kt`, `documentation/Installation.md` |
| REQ-034 Restore backup | 7.2, 7.3, 8.3 | `data/backup/RestoreService.kt`, `ui/backup/BackupScreen.kt` |
| REQ-035 English and fixed formats | 1.3, 2.3, 3.3 | `domain/DateTimeFormats.kt`, `res/values/strings.xml`, `ui/entry/DateTimeInput.kt` |
| REQ-036 Accessibility | 1.3, 5.3, 5.4, 8.1 | `ui/dashboard/`, `ui/home/HomeScreen.kt` |
