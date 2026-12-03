# Test Strategy and Cases

**Status:** Working test application implemented; automated core journeys pass on Android 12. Physical-phone release acceptance remains open.  
**Inputs:** [Business requirements](./BusinessRequirements.md), [architecture](./ArchitectureDesign.md), and [implementation plan](./ImplementationPlan.md).

## Current execution evidence (03.12.2026)

The final combined verification command is:

```sh
JAVA_HOME=$(/usr/libexec/java_home -v 21) \
ANDROID_HOME="$HOME/Library/Android/sdk" \
./gradlew :app:testDebugUnitTest :app:connectedDebugAndroidTest \
  :app:lintDebug :app:lintRelease :app:assembleDebug :app:assembleRelease
```

| Check | Result |
|---|---|
| JVM tests | 15 passed, 0 failed, 0 skipped. |
| Android instrumentation | 23 passed, 0 failed, 0 skipped, on the isolated `AntiHB_Test_API31` Android 12/API 31 emulator. |
| Debug/release lint | Pass, exit 0. Informational pinned-dependency update suggestions and the platform EXIF API recommendation remain; no errors. |
| Debug APK | Builds; development signature verified; install/launch checked on Android 12. |
| Release APK | Compiles; unsigned without an owner key. No signed-release or owner-phone result is claimed. |
| Privacy inspection | Release manifest has no internet permission and references the explicit cloud/device-transfer exclusions. |
| Transfer example | A synthetic exported ZIP was pulled to the Mac and pushed back to the emulator; SHA-256 hashes matched. This is not a physical USB acceptance test. |

The runnable suites are consolidated into `EntryRulesTest`, `DashboardTimelineTest`, `BackupFormatTest`, `StorageBackupTest`, `AppJourneysTest` and `HomeNavigationTest`. Methods include the designed case IDs. The 38 test methods contain multiple assertions; they are **not** a claim that all 95 designed scenarios below have individually passed.

Verified paths include field/overlap rules, minute and DST calculations, counts and clipping, window calculations, zoom bounds and actual pinch gestures, clustered selection, persistence after reopening SQLite, photo reduction/replacement/deletion, transaction-failure preservation, backup validation and byte-preserving photo restore, actual Android destination/source pickers, restore cancellation, failed-save retry, activity recreation, injected time/time-zone refresh, emulator camera capture and cancellation.

Remaining acceptance work includes the full field/date-picker combinations, permission-denial/permanent-denial matrix, all injected delete/camera/read failure variants, full screen-reader/larger-text review, abrupt process interruption at every file/transaction boundary, backup capacity boundaries, cloud/device-transfer behavior on real devices, owner-phone camera/offline/USB/update checks, and owner-controlled signing. Migration testing is not applicable until schema version 2 exists. These gaps remain open, not silently skipped or treated as passed. The owner requested the installable test APK and self-installation instructions rather than a permanent signed release at this stage.

## 1. Scope and execution strategy

Test food and drink recording, heartburn recording, photos, dashboards, the day view, editing and deletion, backup and restore, offline privacy and installation. Include normal flows, invalid input, time boundaries, failures and data preservation. This is a native Android app, not a web or server application: browser, HTTP, Docker and Node.js tests are not needed.

| Tier | Tooling and boundary | Execution |
|---|---|---|
| Unit (U) | Kotlin/JUnit tests of the pure rules: validation, time, charts, timeline layout and backup format; clock and time zone passed in; no Android device | During the relevant phase and in the full unit suite. |
| Storage/integration (I) | Android instrumented tests with real Room/SQLite and isolated app-private files; failing variants substituted through the test container | Android 12 emulator or device; reopen the database and verify stored values and files. |
| Interface (UI) | Android instrumented Compose tests with the test container: isolated database, fixed clock and time zone, fake camera and test backup destination | Emulator or device. Full-flow cases use the real repository. |
| Device acceptance (D) | Signed APK, real camera, Android settings, USB copy and installation behavior | Owner's Android 12 phone, except where a case names an emulator or second device. |

Expected commands after scaffolding are `./gradlew :app:testDebugUnitTest`, `./gradlew :app:connectedDebugAndroidTest`, `./gradlew :app:lintDebug` and `./gradlew :app:assembleRelease`; confirm the task names when the project exists. Run the smallest relevant tests during implementation and all suites, lint and the release build before release. Record command, device and API level, pass, fail and skip counts, and exit code. A nonzero exit code or an unapproved skip of a required test fails its gate.

**Current environment:** JDK 21, the pinned Gradle wrapper, SDK platform 35, API 31 and the isolated Android 12 emulator are available. Android tools are addressed by their SDK paths; a physical phone was not connected.

If a phone, camera or backup-transfer environment is unavailable, run the unit and emulator checks and record exactly which device cases are unverified. A simulated camera, a manifest inspection or an emulator is not proof of real-device behavior.

### Isolation and safety

- Use synthetic entries and synthetic photos only; never use the owner's real health data in tests, reports or logs.
- Automated tests and debug builds use the application ID `com.antihb.debug`, so they never read, change or require removing the release app's data.
- Each test uses its own database and temporary private directory and removes only what it created. Storage tests exercise real SQLite and file access; substitute a failing variant only for the fault under test.
- Time-sensitive tests use the fixed clock and time zone from the test container. Camera fakes are limited to automated tests; real capture is verified on the phone.
- Use an emulator for time-zone, clock and failure simulation. Inject a failing writer rather than filling the phone's storage.
- Run D07 and D10 on a test installation that holds only synthetic data. Once the owner uses the app for real, never uninstall it, clear its data, restore over it or change phone settings without consent and a fresh backup.

## 2. Shared datasets

Both datasets use a clock frozen at **10.03.2026 12:00** in the time zone **Europe/Belgrade**. All times are local. Severity is 5 and descriptions are empty unless a case states otherwise.

**Dataset DS1** is the main dashboard dataset. Its entries are named F (food), D (drink) and H (heartburn).

| Entry | Type | Start or time | End |
|---|---|---|---|
| F1 | Food | Mar 8 08:15 | — |
| F2 | Food | Mar 8 21:00 | — |
| D1 | Drink | Mar 8 09:00 | — |
| H1 | Heartburn | Mar 8 23:55 | Mar 9 00:05 |
| F3 | Food | Mar 9 12:00 | — |
| D2 | Drink | Mar 9 13:00 | — |
| H2 | Heartburn | Mar 9 13:15 | Mar 9 13:20 |
| H3 | Heartburn | Mar 9 14:00 | ongoing |
| F4 | Food | Mar 12 10:00 | — |

Expected chart range for DS1 is **Mar 8–Mar 12 inclusive**:

| Date | Heartburn starts | Food | Drinks |
|---|---:|---:|---:|
| Mar 8 | 1 | 2 | 1 |
| Mar 9 | 2 | 1 | 1 |
| Mar 10 | 0 | 0 | 0 |
| Mar 11 | 0 | 0 | 0 |
| Mar 12 | 0 | 1 | 0 |

Although Mar 10 has zero starts, H3 overlaps its timeline from 00:00 through 12:00. Mar 11 shows no interval for H3 because it lies after the frozen current time. H3 is the latest attack, as the one-attack rule requires of an ongoing attack.

**Dataset DS2** contains a single heartburn attack that starts on **Mar 12 15:00** and has no end. It tests an ongoing attack whose start is in the future.

## 3. Unit test cases

Each row is an independently identifiable case. Run listed values as separate assertions and report failures by case ID.

| ID | Setup and action | Expected result | Requirements |
|---|---|---|---|
| U01 | Validate food and drink with a time and a non-blank description; omit size and photo. | Both are valid. | REQ-003, REQ-004 |
| U02 | Validate each consumption type with an empty, whitespace-only or missing description, or a missing time. | Each is rejected with a field error. | REQ-004 |
| U03 | Validate consumption with a future time and a descriptive size. | Accepted; the time and size are preserved. | REQ-003, REQ-008 |
| U04 | Validate heartburn with a start, severity 1 and no end or description; repeat with severity 10 and a valid end. | Both valid; the first is ongoing and the second completed. | REQ-006, REQ-007 |
| U05 | Validate severity missing, 0 and 11. | Each is rejected. | REQ-007 |
| U06 | Validate heartburn descriptions of 0, 1,000 and 1,001 characters. | The first two are accepted; 1,001 is rejected. | REQ-006 |
| U07 | Validate a missing start, and an end one minute before the start. | Both rejected; the end error names the ordering problem. | REQ-007, REQ-009 |
| U08 | Validate an end equal to the start and an end after it, including a future end. | All accepted; the same-minute attack is completed, not ongoing. | REQ-008, REQ-009 |
| U09 | Resolve **Now** with the clock at 10:05:37. | The result is 10:05:00 and does not depend on the machine's clock. | REQ-008 |
| U10 | In Europe/Belgrade, convert 29.03.2026 02:30, which the clock change skips. | The result is 03:30 (+02:00) and is flagged as adjusted. | REQ-008, REQ-024 |
| U11 | In Europe/Belgrade, convert 25.10.2026 02:30, which occurs twice. | The result is the first occurrence (+02:00). | REQ-008, REQ-024 |
| U12 | Calculate the day boundaries for Europe/Belgrade on 29.03.2026 and 25.10.2026. | The days last 23 and 25 hours; the boundaries are consecutive local midnights. | REQ-017, REQ-024 |
| U13 | Calculate the chart range and counts for DS1. | The five-day range and every count match the DS1 table. | REQ-013, REQ-014, REQ-015, REQ-018 |
| U14 | Calculate the chart for no entries; then for a single food entry on Mar 12 with the DS1 clock. | The first is the empty state; the second covers Mar 10–12 with zero counts on Mar 10–11. | REQ-015, REQ-021 |
| U15 | Calculate the chart for one completed attack from Mar 9 to Mar 12 with the DS1 clock. | The range is Mar 9–12; one attack is counted on Mar 9 and none on Mar 10–12. | REQ-015, REQ-018 |
| U16 | Calculate H1's intervals on Mar 8 and Mar 9 in DS1. | Mar 8 shows 23:55–24:00 and Mar 9 shows 00:00–00:05; the count stays on Mar 8. | REQ-017, REQ-018 |
| U17 | Calculate an attack that ends exactly at Mar 9 00:00; separately, a same-minute attack at Mar 9 00:00. | The first has no interval on Mar 9; the second is a point on Mar 9. | REQ-017, REQ-018 |
| U18 | Calculate H3 on Mar 10 in DS1. Calculate the DS2 attack on Mar 12, then advance the clock to Mar 12 15:02 and recalculate. | H3 runs 00:00–12:00. The DS2 attack first has only a start marker, then a 15:00–15:02 interval. | REQ-019 |
| U19 | Group a food instant `2026-03-08T23:30Z` in Europe/Belgrade, then in America/New_York. | It falls on Mar 9 in Belgrade and Mar 8 in New York; the stored instant is unchanged. | REQ-024 |
| U20 | Place food exactly at local midnight and one minute before it. | Midnight belongs to the new day only; the earlier minute to the previous day only. | REQ-015, REQ-017, REQ-024 |
| U21 | Request the seven days in the middle of a three-year range that has entries on its first and last day. | Exactly the seven requested days are returned, all with zero counts; the range bounds are the first and last entry days. | REQ-015 |
| U22 | Validate consumption descriptions of 200 and 201 characters and sizes of 100 and 101 characters; validate text with leading and trailing spaces. | 200 and 100 are accepted; 201 and 101 are rejected; the stored text is trimmed. | REQ-003, REQ-004 |
| U23 | Truncate 10:05:37 to the minute; validate an attack whose start is **Now** at 10:05:37 and whose selected end is 10:05. | The time becomes 10:05:00; the attack is valid and lasts zero minutes. | REQ-008, REQ-009 |
| U24 | With an attack 10:00–10:10 saved, validate new attacks 10:05–10:15, 10:02–10:04, 09:50–10:20 and 10:00–10:00; then 10:10–10:12 and 09:50–10:00; then the saved attack edited to 10:00–10:12. | The first four are rejected by the one-attack rule; the two touching attacks and the edit are accepted. | REQ-027 |
| U25 | With an ongoing attack from 14:00 saved, validate 15:00–15:05, an ongoing attack from 15:00, 13:50–14:10, 13:00–13:30 and 13:50–14:00. With 13:00–13:30 also saved, clear its end. | The first three are rejected; 13:00–13:30 and 13:50–14:00 are accepted; clearing the end is rejected. | REQ-010, REQ-027 |
| U26 | With the default locale set to US English, format the local date and time 3 December 2026, 14:05. | The results are `03.12.2026` and `14:05`. | REQ-035 |
| U27 | Determine the attack for the **End heartburn** button with no attacks, with DS1, with DS2, and with DS2 when the clock is Mar 12 15:00. | None; H3; none; the DS2 attack. | REQ-026 |
| U28 | Lay out a two-minute attack, and a food and a drink sharing one minute several hours later, at the six-hour zoom on a 360 dp wide screen; request zooms beyond both limits. | The attack's touch target is at least 48 dp; the food and drink form one cluster holding both; zoom is clamped to the whole day and to 30 minutes. | REQ-031 |
| U29 | Serialize a food entry with size and photo, a drink without them, a completed attack and an ongoing attack; parse the result. | The parsed entries equal the originals in every field, including the absent end and photo. | REQ-033 |
| U30 | Parse backup content with a newer format version, malformed entries, an attack with severity 11, two overlapping attacks, and an entry naming a photo that the archive lacks. | Each is rejected with a specific reason. | REQ-034 |

## 4. Storage and integration cases

| ID | Setup and action | Expected result | Requirements |
|---|---|---|---|
| I01 | Save a food entry, a drink entry, a completed attack and an ongoing attack into an isolated real database; close and reopen it. | Each keeps its type, ID and fields; the ongoing end stays absent; stored times have no seconds. | REQ-003, REQ-006, REQ-007, REQ-008, REQ-022 |
| I02 | Edit an entry and reopen the database; delete a different entry and reopen again. | The edit persists; the deleted entry is absent; other entries are unchanged. | REQ-010, REQ-011, REQ-022 |
| I03 | Save a private photo with an entry, reopen the database and photo store, and read the photo. | The file is readable through the stored reference and is not in the public gallery. | REQ-005, REQ-022 |
| I04 | Inject a database failure while saving a new entry with a photo. | The save reports failure and stores no record; a retry is possible; cleanup never deletes a referenced photo. | REQ-022, REQ-025 |
| I05 | Retake an entry's photo, with a failure injected before the database change commits. | The record and its old photo remain readable; the failure is reported; the new file is removed by cleanup. | REQ-010, REQ-022, REQ-025 |
| I06 | Retake a photo, remove a photo and delete an entry with a photo; interrupt one of them after the commit but before the file deletion, then run the start-up cleanup. | References stay valid; unreferenced files are deleted; referenced files and the files of an active form are kept. | REQ-010, REQ-011, REQ-022, REQ-028 |
| I07 | Delete the file of a referenced photo, then read the photo through the photo store. | An explicit error is returned; the entry's record is unchanged. | REQ-025 |
| I08 | Inject a failure while saving an edit and while deleting an entry, with and without a photo. | An error is returned; the saved entry and its photo remain intact. | REQ-010, REQ-011, REQ-025 |
| I09 | Check that the version 1 schema file exists under `app/schemas/`. Once a later schema version exists, open a database created with the previous version and run the migration. | The schema file exists. A migration keeps every record, time, type and photo reference. The migration part is not applicable, and not passed, until a second schema version exists. | REQ-022 |
| I10 | Observe entry changes; create an entry, move it to another day and delete it. | Observers receive each change; no count remains on the old day. | REQ-010, REQ-011, REQ-013, REQ-014 |
| I11 | With an ongoing attack stored, save a later attack through the repository. With a completed attack stored, save an overlapping attack and edit another attack to overlap it. | Each save fails with the one-attack error and the stored attacks are unchanged. | REQ-027 |
| I12 | Store a synthetic 4,000 × 3,000 pixel photo taken in portrait orientation. | The stored photo's longest side is 1,600 pixels; orientation and proportions are preserved. | REQ-028 |
| I13 | Create a backup of DS1 with two photos and restore it into an empty isolated app. | Every entry and photo equals the original; the manifest counts match. | REQ-033, REQ-034 |
| I14 | Restore a DS1 backup into an app that holds different entries and photos. | Only the backup's entries remain; the previous photo files are deleted; the staging directory is empty. | REQ-034 |
| I15 | Try to restore a truncated archive, a file that is not an archive, an archive without a manifest, a newer format version and an archive containing an invalid entry. | Each is rejected with a reason; existing entries and photos are unchanged; the staging directory is empty. | REQ-025, REQ-034 |
| I16 | Inject a failure into the restore transaction, then retry without it. | The first restore reports failure, leaves existing entries and photos unchanged and removes the newly copied files; the retry succeeds. | REQ-025, REQ-034 |
| I17 | Create a backup while one referenced photo file is missing. | The backup completes and reports one photo not included; that entry is in the backup without a photo. | REQ-033 |
| I18 | Inject a write failure at the destination during a backup. | The failure is reported, no success is shown and the app's data is unchanged. | REQ-025, REQ-033 |

## 5. Interface cases

| ID | Setup and action | Expected result | Requirements |
|---|---|---|---|
| UI01 | Launch with no entries; inspect Home and select Add data. | Add data is in the upper half; Dashboard and Backup and restore are available; End heartburn is not shown; Add food, Add drinks and Add heartburn are offered. | REQ-001, REQ-002, REQ-026 |
| UI02 | For each consumption type, choose Now, enter a description and size and save; reopen the app and inspect the details. | The app returns to Home and confirms the save; the type, time, description and size are saved and displayed. | REQ-003, REQ-008, REQ-020, REQ-022, REQ-029 |
| UI03 | Try to save each consumption type with a blank description; enter a description without size or photo and save; type 201 characters into a description. | A field error prevents the blank save; the corrected entry saves; the field holds 200 characters. | REQ-003, REQ-004 |
| UI04 | Record an attack with a selected start and end, severity 10 and a 1,000-character description; reopen the app. | The full values are shown; the completed attack persists. | REQ-006, REQ-007, REQ-008, REQ-022 |
| UI05 | Try to save an attack with an end before the start, and one with no severity selected; type 1,001 characters into the description. | Each invalid save is rejected with a field error and stores nothing; the description field holds 1,000 characters. | REQ-006, REQ-007, REQ-009 |
| UI06 | Save an ongoing attack; open its details, edit the end to a later time, save and reopen the app. | It is first ongoing, then completed with the chosen end, also after the restart. | REQ-007, REQ-010, REQ-020, REQ-022 |
| UI07 | Enter a future time for a food entry and a future start for an attack. | Both save and display at the selected future times; Now uses the test clock. | REQ-008 |
| UI08 | With an empty database, open Dashboard and each cadence option. | The app reports that there is no data and offers a route to Add data; no chart data is invented. | REQ-012, REQ-021 |
| UI09 | Load DS1 and open heartburn cadence; scroll to the first and the last date. | The chart opens with today, 10.03.2026, in view; each day has one labeled bar with the DS1 heartburn count; all five dates are reachable, oldest on the left. | REQ-013, REQ-015, REQ-030 |
| UI10 | Load DS1 and open hybrid cadence; scroll through all dates. | The chart opens with today in view; each day has three identified bars with the DS1 counts, including zeros. | REQ-014, REQ-015, REQ-030 |
| UI11 | With DS1, select each category's bar for Mar 9, and the zero bars for Mar 11 in both modes. | Each selection opens that date; all three Mar 9 bars open the same day; zero bars are selectable. | REQ-016 |
| UI12 | With DS1, open the day views of Mar 8 and Mar 9 and select H1. | Food and drink events appear at their times; H1 is clipped at midnight on both days; selecting it opens its details. | REQ-017, REQ-018, REQ-020 |
| UI13 | With DS1, inspect the day views of Mar 10, Mar 11 and Mar 12. With DS2, inspect Mar 12. | Mar 10 shows H3 from 00:00 through 12:00 despite zero starts; Mar 11 shows no interval; Mar 12 shows F4. With DS2, Mar 12 shows a start marker at 15:00 and no interval. | REQ-017, REQ-019 |
| UI14 | With a same-minute attack, and separately an attack ending exactly at midnight, inspect the days concerned. | The same-minute attack is selectable on its start day; no interval appears after the midnight end. | REQ-017, REQ-018, REQ-020 |
| UI15 | Open the details of a food entry with a photo, a drink entry and an attack. | Each shows its recorded fields and photo where present; edit and delete are available. | REQ-003, REQ-006, REQ-020 |
| UI16 | With DS1, edit F1's time from Mar 8 to Mar 9, then inspect both charts and day views. | The edit returns to the entry's details; the Mar 8 food count drops by one and Mar 9 rises by one; the event moves, also after a restart. | REQ-010, REQ-014, REQ-017, REQ-022, REQ-029 |
| UI17 | Request deletion of an entry and cancel; request it again and confirm. | Canceling keeps the entry; confirming returns to the day view and removes it from details, counts and timeline, also after a restart. | REQ-011, REQ-013, REQ-014, REQ-022, REQ-029 |
| UI18 | Inject a write failure and try to save a filled form. | An error is shown, no success is claimed, and the values remain for a retry. | REQ-025 |
| UI19 | In Europe/Belgrade, select 29.03.2026 02:30 and save; select 25.10.2026 02:30 and save. | The first is shown and saved as 03:30 with a notice that it was adjusted; the second is saved as its first occurrence. | REQ-008, REQ-024 |
| UI20 | With a chart and a day view open, change the test time zone; advance the test clock across midnight and during an ongoing attack. | Dates and counts regroup in the new zone; the day rolls over and the ongoing interval grows without editing entries. | REQ-019, REQ-024 |
| UI21 | With large text and screen-reader semantics, inspect the forms, both charts and the day view, including zero bars. | Categories are identified by labels, not only color; each control describes its date, category and count; nothing is cut off or unreachable. | REQ-036 |
| UI22 | Fill a food form and open the camera; cancel it, deny the permission, then deny it permanently. | The form values remain each time; the denial is explained; a permanent denial explains how to enable the permission in the phone's settings; the entry can be saved without a photo. | REQ-003, REQ-005, REQ-025 |
| UI23 | Edit a saved attack so that its end is before its start, then so that it overlaps another attack; try to save each, then leave the form. | Each save is rejected with an explanation; the stored attack is unchanged. | REQ-009, REQ-010, REQ-027 |
| UI24 | With an ongoing attack saved, add a heartburn attack that starts now. | The save is rejected with a message that an attack is still ongoing; nothing is stored. | REQ-027 |
| UI25 | With DS1, open Home, select End heartburn and save. With DS2, open Home, then advance the clock to Mar 12 15:00. | With DS1 the button is shown and opens H3 with the end preset to 10.03.2026 12:00; after saving, H3 is completed and the button is gone. With DS2 the button appears only when the clock reaches the start. | REQ-026 |
| UI26 | Edit a food entry that has a photo: retake the photo and save; edit again, remove the photo and save; restart. | The details show the new photo, then none; each old file is deleted; the result persists. | REQ-010, REQ-028 |
| UI27 | Fill the food form and the heartburn form; rotate the screen and recreate the activity. | Every entered value is retained, including selected times and severity. | REQ-003, REQ-006 |
| UI28 | Change a form and navigate back; cancel the prompt; navigate back again and confirm. Navigate back from an unchanged form. | The prompt appears only for the changed form; canceling keeps the values; confirming discards them and saves nothing. | REQ-029 |
| UI29 | With DS1 on Mar 9, pinch in to the limit and out to the limit; scroll while zoomed in; select H2. | The timeline opens showing about six hours; zoom stops at 30 minutes and at the whole day; the timeline scrolls; the five-minute attack H2 stays selectable. | REQ-031 |
| UI30 | Add a food and a drink in the same minute as an attack's start and tap that point; choose one entry. With DS1, inspect the entry list for Mar 9. | A chooser lists all three and opens the chosen entry's details. The list shows the day's entries in time order, including H1's part of that day, and each opens its details. | REQ-020, REQ-031 |
| UI31 | With DS1, open Mar 9 and use the next-day and previous-day controls to both ends of the range. | The date is shown as 09.03.2026 and changes one day at a time; the controls are disabled at 08.03.2026 and 12.03.2026. | REQ-032, REQ-035 |
| UI32 | Set the emulator to US English with a 12-hour clock; open the forms, both charts, a day view and entry details. | All text is English; dates appear as day.month.year and times in 24-hour form; the date selection starts weeks on Monday. | REQ-035 |
| UI33 | From Home open Backup and restore; create a backup to a test destination; repeat and cancel the location picker. | The screen states that the file is not encrypted; success shows the file name; canceling changes nothing and shows no error. | REQ-001, REQ-033 |
| UI34 | While the app holds other entries, choose a valid DS1 backup; cancel the confirmation, then repeat and confirm. Then choose an invalid file. | Canceling leaves the data unchanged; confirming replaces it and the charts show the DS1 counts; the invalid file is rejected with an explanation and the data is unchanged. | REQ-034 |
| UI35 | Make a saved entry's photo file unreadable and open the entry's details. | An explicit photo error is shown beside the entry's other fields; retake and remove are offered. | REQ-020, REQ-025, REQ-028 |
| UI36 | Fill a food form, open the camera, recreate the activity as Android does under memory pressure, then capture. | The form values are retained and the captured photo is attached. | REQ-005 |
| UI37 | On an unsaved food form, take a photo, retake it, then remove it and save. | The form shows the latest photo, then none; the entry is saved without a photo and no photo file remains. | REQ-028 |

## 6. Device, privacy and release cases

Run on the owner's Android 12 phone with consent and synthetic data, unless a case names an emulator or a second device.

| ID | Setup and action | Expected result | Requirements |
|---|---|---|---|
| D01 | Build a signed release APK and install it on the phone. | Installation succeeds and the app opens on Android 12 without an account. | REQ-022, REQ-023 |
| D02 | With the internet unavailable, create and review each entry type, open both charts, edit an entry and restart the app. | The journeys work offline and the synthetic entries persist. | REQ-003, REQ-006, REQ-010, REQ-012, REQ-022, REQ-023 |
| D03 | Grant the camera permission, capture a synthetic photo for a food entry and for a drink entry, save and restart. | Each photo appears in its own entry; the app creates no copy in the public gallery. | REQ-003, REQ-005, REQ-020, REQ-022 |
| D04 | Deny the camera permission; separately make a capture fail without filling the phone's storage. | A useful error is shown, the form values remain and saving without a photo is possible. | REQ-005, REQ-025 |
| D05 | Inspect the merged release manifest, the dependency list and the test logs; exercise the offline flows. | There is no internet permission, account requirement, analytics or crash upload, and no health content in logs. The only data leaving the app is a backup file the user creates. Working offline alone does not prove this. | REQ-023 |
| D06 | With synthetic data and the release backup rules, test Android cloud backup on Android 12, and device-to-device transfer with a second device, also on the release target version. | Neither mechanism restores the app's entries or photos. Record the devices and procedure; mark a mechanism that cannot be exercised as unverified. | REQ-023 |
| D07 | After creating a backup, install a newer signed APK with the same application ID and key and a higher version code over a synthetic-data installation. | The update succeeds without uninstalling; all entries and photos are intact. | REQ-022 |
| D08 | On the phone, set a larger font size and enable the screen reader; scroll both charts, open a zero-count day, pinch-zoom the timeline and select a short attack. | Labels, counts and touch targets are usable; pinch zoom is smooth; no control is unreachable or hidden. | REQ-031, REQ-036 |
| D09 | On an emulator, not the owner's phone, change the time zone and select times on a clock-change date; restore the settings afterwards. | Display and grouping use the new zone; adjusted times match U10, U11 and UI19. | REQ-024 |
| D10 | On the phone, create a backup of synthetic entries with photos; copy it to the computer over USB; clear the test installation's data or reinstall it; copy the file back and restore it. | Every entry and photo is restored; the copy steps in the installation guide work as written. | REQ-033, REQ-034 |

## 7. Requirement-to-test coverage

This table is derived from the requirement columns above.

| Requirement | Test cases |
|---|---|
| REQ-001 | UI01, UI33 |
| REQ-002 | UI01 |
| REQ-003 | U01, U03, U22, I01, UI02, UI03, UI15, UI22, UI27, D02, D03 |
| REQ-004 | U01, U02, U22, UI03 |
| REQ-005 | I03, UI22, UI36, D03, D04 |
| REQ-006 | U04, U06, I01, UI04, UI05, UI15, UI27, D02 |
| REQ-007 | U04, U05, U07, I01, UI04, UI05, UI06 |
| REQ-008 | U03, U08, U09, U10, U11, U23, I01, UI02, UI04, UI07, UI19 |
| REQ-009 | U07, U08, U23, UI05, UI23 |
| REQ-010 | U25, I02, I05, I06, I08, I10, UI06, UI16, UI23, UI26, D02 |
| REQ-011 | I02, I06, I08, I10, UI17 |
| REQ-012 | UI08, D02 |
| REQ-013 | U13, I10, UI09, UI17 |
| REQ-014 | U13, I10, UI10, UI16, UI17 |
| REQ-015 | U13, U14, U15, U20, U21, UI09, UI10 |
| REQ-016 | UI11 |
| REQ-017 | U12, U16, U17, U20, UI12, UI13, UI14, UI16 |
| REQ-018 | U13, U15, U16, U17, UI12, UI14 |
| REQ-019 | U18, UI13, UI20 |
| REQ-020 | UI02, UI06, UI12, UI14, UI15, UI30, UI35, D03 |
| REQ-021 | U14, UI08 |
| REQ-022 | I01, I02, I03, I04, I05, I06, I09, UI02, UI04, UI06, UI16, UI17, D01, D02, D03, D07 |
| REQ-023 | D01, D02, D05, D06 |
| REQ-024 | U10, U11, U12, U19, U20, UI19, UI20, D09 |
| REQ-025 | I04, I05, I07, I08, I15, I16, I18, UI18, UI22, UI35, D04 |
| REQ-026 | U27, UI01, UI25 |
| REQ-027 | U24, U25, I11, UI23, UI24 |
| REQ-028 | I06, I12, UI26, UI35, UI37 |
| REQ-029 | UI02, UI16, UI17, UI28 |
| REQ-030 | UI09, UI10 |
| REQ-031 | U28, UI29, UI30, D08 |
| REQ-032 | UI31 |
| REQ-033 | U29, I13, I17, I18, UI33, D10 |
| REQ-034 | U30, I13, I14, I15, I16, UI34, D10 |
| REQ-035 | U26, UI31, UI32 |
| REQ-036 | UI21, D08 |

## 8. Phase gates and evidence

| Phase | Minimum cases before passing the gate |
|---|---|
| 1 | UI01; the merged debug manifest has no internet permission and carries the backup rules. The release manifest is checked in phase 8. |
| 2 | U01–U12, U19–U20, U22–U26; I01–I02, the database-only part of I08, the schema-file part of I09, and I11. |
| 3 | UI02–UI05, UI07, UI18–UI19, UI24, UI27–UI28. Until the details screen exists, verify saved values through the data layer; the detail-display assertions of UI02, UI04 and UI07 are completed in phase 6. |
| 4 | I03–I07, the photo part of I08, I12; UI22, UI36–UI37; D04 and the capture and persistence checks of D03. |
| 5 | U13–U18, U21, U28; UI08–UI14, UI20–UI21, UI29–UI31. The assertions of UI12, UI14 and UI30 that open entry details are completed in phase 6. |
| 6 | U27; I10; UI06, UI15–UI17, UI23, UI25–UI26, UI32, UI35; the deferred detail assertions from phases 3 and 5; the details check of D03. |
| 7 | U29–U30; I13–I18; UI33–UI34. |
| 8 | All automated cases, lint and the release build; D01–D10. |

For each run, record the case ID, build version, device, API level and time zone where relevant, the result, the command and exit code where automated, and the reason for any failure or skip. Store only synthetic evidence. A failed or unexecuted required case is not a pass. Confirm that all requirements have passing evidence and that the signed APK is installed and updated in place before declaring completion.
