# Architecture Design: Food, Drink and Heartburn Tracker

## 1. Purpose and design decisions

This design implements [BusinessRequirements.md](./BusinessRequirements.md). The application is for one person's Android 12 phone and is installed directly, without an app store, account, server or internet connection.

| Decision | Design |
|---|---|
| Application | One native Android application, written in Kotlin; application ID `com.antihb` |
| User interface | Jetpack Compose and Material Design components; English text; fixed day-month-year and 24-hour formats |
| Minimum Android version | Android 12 (API 31), matching the owner's phone |
| Data | Room database on the phone; photos in app-private internal storage; times stored to the minute |
| Camera | CameraX for an in-app camera capture |
| Charts | Compose-based, horizontally scrollable daily bars and a zoomable day timeline |
| Backup | A backup file that the owner creates and restores through Android's file picker and copies to a computer over USB |
| Wiring | Manual constructor injection through one application container; no injection framework |
| Distribution | A signed release APK installed directly on the phone |
| Connectivity | No backend, cloud synchronization, analytics or internet permission |

The minimum version is intentionally limited to the owner's phone rather than older devices. The build targets a current stable Android SDK while retaining support for Android 12. Exact dependency and SDK versions are selected and pinned in the first implementation task.

## 2. System context

```mermaid
flowchart LR
    U[Owner] -->|Enters and reviews data| APP[Android application]
    APP -->|Reads and writes| DB[(Private local database)]
    APP -->|Stores and reads| PHOTOS[(Private photo files)]
    APP -->|Captures a photo| CAMERA[Phone camera]
    APP -->|Writes and reads on request| BACKUP[Backup file in a folder the owner chooses]
    BACKUP <-->|Copied over USB by the owner| PC[Computer]
    PC -->|Builds and installs signed APK| APP
```

The installed app contains everything needed to operate. The APK contains the application, not the owner's recorded entries. No external service participates in normal use.

## 3. Application structure

```mermaid
flowchart TD
    UI[Compose screens and navigation]
    VM[Screen state and actions]
    DOMAIN[Pure rules: validation, time, charts, timeline layout]
    REPO[Entry repository]
    PHOTO[Photo store]
    BK[Backup and restore service]
    ROOM[(Room database)]
    FILES[(Private photo files)]
    DOC[Chosen backup file]
    CAM[CameraX capture]
    MON[Time change monitor]
    UI --> VM
    UI --> CAM
    CAM --> PHOTO
    VM --> DOMAIN
    VM --> REPO
    VM --> BK
    VM --> MON
    REPO --> DOMAIN
    REPO --> ROOM
    REPO --> PHOTO
    PHOTO --> FILES
    BK --> REPO
    BK --> PHOTO
    BK --> DOC
```

- **Screens and navigation** present forms, charts and errors; they contain no database queries.
- **Screen state and actions** hold form state, load data and request saves, edits, deletes, backups and restores. Form state, including a pending photo, is kept in saved state so it survives rotation and the app being recreated while the camera is open.
- **Pure rules** validate entries, enforce the one-attack rule, truncate times to the minute, calculate day counts, timeline intervals and timeline layout, and format dates. They depend on nothing else and take the clock and time zone as inputs, so they are unit-testable.
- **Entry repository** provides observable access to entries and coordinates database records with photo files. Database changes refresh the affected screens.
- **Photo store** owns temporary and final photo files. The camera writes only through it.
- **Backup and restore service** writes and reads backup files (section 6).
- **Time change monitor** reports time-zone changes, clock changes, day rollover and a tick each minute while a time-dependent screen is visible.

**Wiring and testability.** One `AppContainer`, created by the application, constructs the clock, time-zone provider, database, repository, photo store, backup service and monitor, and hands them to the screens' state holders. The database, file and document access behind the repository, photo store and backup service are interfaces. Tests install a replacement container with an isolated database and directories, a fixed clock and time zone, a fake camera, and variants that fail on demand. This is how the test cases inject failures and control time; no injection framework is used.

This is a single application module with clear internal boundaries. Add modules only if implementation shows a concrete need.

## 4. Screens and navigation

```text
Home
├── Add data
│   ├── Add food ───── Food form ───── optional camera ── Save ── Home
│   ├── Add drinks ─── Drink form ──── optional camera ── Save ── Home
│   └── Add heartburn ─ Heartburn form ─────────────────── Save ── Home
├── End heartburn (only while an attack is ongoing) ── Heartburn form with end preset
├── Dashboard
│   ├── Heartburn cadence ── Day view ── Entry details
│   └── Hybrid cadence ───── Day view ── Entry details
│                                         ├── Edit ── Entry details
│                                         └── Delete confirmation ── Day view
└── Backup and restore
    ├── Create backup ── choose location ── result
    └── Restore backup ── choose file ── replace confirmation ── result
```

**Home.** **Add data** is in the top half. **End heartburn** appears directly below it only when an attack has no end and its start is at or before the current minute; it opens that attack's form with the end preset to the current minute. **Dashboard** follows, and **Backup and restore** is a less prominent entry.

**Forms.** Date and time fields offer **Now** and date/time selection. Text fields stop accepting input at their limit (200, 100 and 1,000 characters) and show the count. Severity is a selector with the ten values 1–10 and nothing preselected for a new attack. The heartburn end is optional and can be cleared. Field-specific errors are shown on save, including the one-attack rule. A new entry returns to Home with a confirmation message; an edit returns to the entry's details. Leaving a form with unsaved input asks for confirmation. Entered values are kept if camera capture is canceled or a save fails.

**Photos.** The food and drink forms show the pending or saved photo with **Retake** and **Remove** actions. If camera permission has been permanently denied, the form explains how to enable it in the phone's settings; the entry can still be saved without a photo.

**Charts.** Both chart modes run from the oldest day on the left to the newest on the right, open with today in view, scroll horizontally, display counts and allow selection of every day. A zero-count day keeps a visible, selectable target showing `0`. Selecting any hybrid bar for a date opens the same day view. An empty dashboard explains that no data exists and offers a route to Add data.

**Day view.** The view shows the date with previous-day and next-day controls limited to the chart range, the timeline, and below it a list of the day's entries in time order. Section 7 defines the timeline behavior. Selecting an entry on the timeline or in the list opens its details.

**Presentation.** All text is English. The interface runs with a fixed English locale that uses day-month-year order and Monday as the first day of the week, and dates and times are formatted explicitly as `dd.MM.yyyy` and `HH:mm`, independent of the phone's regional settings. Food, drinks and heartburn are identified by labels as well as color. Interactive elements carry screen-reader descriptions of dates, categories and counts, and layouts remain usable with larger text.

## 5. Data design

Use two logical tables with stable generated identifiers. Store timestamps as UTC instants truncated to the minute, and convert to the phone's current time zone for presentation and grouping.

| Entity | Fields | Rules |
|---|---|---|
| Consumption entry | ID, type (`FOOD` or `DRINK`), occurred-at instant, description, optional size, optional private photo reference | Type and time required; description 1–200 characters after trimming; size at most 100 characters. |
| Heartburn attack | ID, start instant, optional end instant, severity, optional description | Severity is an integer 1–10; description at most 1,000 characters; end, if present, at or after start; no overlap with another attack. |

An absent end denotes an ongoing attack. Food and drink share an entity because their fields and behavior are identical; the type preserves separate chart counts. Text is trimmed before validation and storage.

**One-attack rule.** Treat an ongoing attack's end as unbounded. Two attacks `A` and `B` conflict when they have the same start, or when `A.start < B.end` and `B.start < A.end`. An attack may therefore start in the minute another ends, a same-minute attack is a point, and nothing can start after an ongoing attack's start. An edited attack is not compared with itself. The pure rule is evaluated again inside the save transaction, so the database can never hold conflicting attacks.

**Validation and schema.** Validation runs in the pure rules on both creation and edit, with database constraints where practical. The Room schema is exported to `app/schemas/` and kept under version control from version 1, so that every later schema change can ship with an explicit, tested migration. No destructive fallback migration is allowed.

### Photo lifecycle and failure handling

Photos are files, not database blobs. The database stores an app-managed relative reference. There is at most one photo per food or drink entry.

1. Request camera permission only when the user chooses to take a photo. Explain a denial, a permanent denial or an unavailable camera, and allow saving without a photo.
2. Capture into a temporary app-private file, reduce it so its longest side is at most 1,600 pixels, and keep its orientation. Canceling discards the temporary photo without discarding the form.
3. On save, place the photo under a unique final app-private name and save its reference with the entry. On failure, keep the form and report the error; do not report success.
4. On retake, removal or entry deletion, commit the database change first, then delete the old file.
5. At each app start, when no form or capture is active, delete photo files that no entry references and abandoned temporary files. A referenced photo is never deleted.
6. If a referenced file cannot be read, the photo store returns an explicit error; the details screen shows it and still offers retake and remove, and the entry's other fields remain available.

Database and file changes are not one atomic transaction. This ordering preserves the existing record and photo if an operation fails; the start-up cleanup removes files orphaned by an interruption.

## 6. Backup and restore

The app never reaches into shared storage by itself. For a backup, Android's file picker lets the owner choose the destination, for example the phone's Download folder; for a restore, it lets the owner choose the file. No storage permission is needed.

```text
antihb-backup-YYYYMMDD-HHmm.zip
├── manifest.json   format version, app version, creation time, entry counts, photos not included
├── entries.json    every food, drink and heartburn entry
└── photos/         one file per included photo
```

**Create backup.** Read all entries in one database snapshot and write the manifest, the entries and each referenced photo to the chosen destination. A referenced photo that cannot be read is left out: its entry is written without a photo and the manifest counts it. The result names the file and reports how many photos were not included. If the picker is canceled nothing happens. If writing fails, the error is reported, no success is shown, and the incomplete file is deleted where the destination allows it.

**Restore backup.**

1. Copy the chosen file into an app-private staging directory. Reject it if it is not a readable archive, lacks the manifest or entries, has a format version newer than the app supports, lists a photo that is missing, or contains paths outside the expected layout.
2. Parse the entries and validate every one with the same rules as manual entry, including the one-attack rule. Any invalid entry rejects the whole file.
3. Ask for confirmation, stating that all current entries and photos will be replaced.
4. Copy the staged photos into the photo store under new unique names.
5. In one database transaction, delete all current entries and insert the restored ones with their new photo references.
6. After the commit, delete the previously referenced photos and the staging directory.

A failure at any step before the commit removes the staged and newly copied files and leaves the existing data untouched. An interruption after the commit leaves only unreferenced files, which the start-up cleanup removes. Older format versions remain readable; a format change increments the version in the manifest.

**Copying to a computer.** The owner copies the backup file between the phone and the computer over USB. A Mac does not show an Android phone's storage by itself: use a file-transfer tool on the Mac, or `adb pull` and `adb push` from the development tools. The installation guide documents both directions.

## 7. Time, charts and timeline

**Time rules.** Every recorded time is truncated to the minute before validation; **Now** is the current minute when it is chosen. The device's current time zone determines date labels, day grouping and day boundaries. Instants are stored, not local dates, so entries regroup correctly if the time zone changes. A selected local time is converted with the platform's standard resolution: a time skipped by a clock change moves forward by the length of the gap, and the form shows the adjusted value; a repeated time resolves to its first occurrence. No custom date/time picker is needed.

**Refresh.** Screens recalculate when entries change and when the time change monitor reports a time-zone change, a clock change, a day rollover or, for ongoing intervals and the **End heartburn** button, a new minute.

**Day boundaries.** For a selected local date, the day interval runs from the start of that date to the start of the next date in the current time zone. On a clock-change day it contains 23 or 25 hours; the timeline shows the actual local hours, with a repeated hour appearing twice.

### Daily charts

- Count each consumption entry on its occurrence date and each attack on its start date. An overnight attack is not counted again on its end date.
- Show all dates from the earliest recorded start, end or consumption time through today; extend the end to the latest recorded date if that is later. If all dates are in the future, start at today. Fill missing dates with zero counts.
- With no entries, show the empty state instead of a date range.
- Calculate counts for a requested window of dates rather than for the whole range, and render days lazily. Both chart modes use the same date and count rules.

### Day timeline

- Show consumption events whose time falls within the selected day.
- For a completed attack, show the intersection of its interval with the selected day; a same-minute attack is a point on its start day.
- For an ongoing attack, use the current minute as the temporary end. If its start is in the future, show its start marker but no interval.
- Clip intervals to the day boundaries. An end exactly at midnight creates no interval on the following day.

**Layout and interaction.** A pure layout function maps the day's entries and a zoom level to marker positions, so it can be unit-tested.

- Zoom is expressed as the time span visible in one screen width. It opens at six hours, is limited to the range from the whole day down to 30 minutes, and changes by pinching around the pinch point. The timeline scrolls horizontally whenever the day is wider than the screen.
- It opens positioned at the current time when the day is today, otherwise at the day's first entry, or at the start of the day when there is none.
- Intervals are drawn at their true width but never narrower than a small minimum mark. Every entry has a touch target of at least 48 dp.
- When the touch targets of two or more entries overlap at the current zoom, a tap opens a chooser listing those entries. Zooming in separates them.
- The entry list below the timeline contains every entry shown on it, in time order, so each entry is always reachable without precise tapping.

## 8. Privacy, security and reliability

- Keep the database and photos in app-private internal storage; do not put photos in the public gallery. Do not log descriptions, photos or health details.
- Do not request internet access, add advertising, analytics or crash-upload services, or configure network transmission.
- Exclude the app's data from Android cloud backup and device-to-device transfer through the manifest and data-extraction rules. The owner's manual backup file is the only supported way to move or recover data.
- A backup file leaves app-private storage by the owner's explicit action and is not encrypted. The backup screen says so before a backup is created.
- Rely on Android's app sandbox, device encryption and the owner's phone lock for baseline protection. The app adds no separate login.
- Surface permission, camera, storage, save, backup and restore failures with actionable messages. Never discard existing records silently or report a failed operation as successful.

## 9. Build, installation and updates

1. **Tooling.** Development needs a JDK, the Android SDK with platform tools (`adb`), the API 31 platform and an Android 12 emulator image. The project is a Git repository whose ignore rules exclude `local.properties`, build output, signing keys and their passwords, and backup files.
2. **Two application IDs.** Release builds use `com.antihb`. Debug builds and all automated tests use `com.antihb.debug`, so they install beside the release app and can never touch or require removing the owner's real data.
3. **Signing.** The owner creates one release signing key and keeps it, with its passwords, outside the repository. Losing it prevents installing updates over the existing app.
4. **Installation.** Build the signed release APK and install it with `adb install`, or copy it to the phone and open it; Android may ask to allow installation from that source. No app-store account or hosted service is required.
5. **Updates.** Build with the same application ID and signing key and a higher version code, and install it over the existing app. Create a backup first. Entries and photos remain intact.

The application ID must not change after the first release. Uninstalling the app removes its data; restore it from a backup file.

## 10. Verification strategy

[TestCases.md](./TestCases.md) defines the unit, storage, interface and device cases, their fixed test data and expected results, and which cases gate each phase of [ImplementationPlan.md](./ImplementationPlan.md).

## 11. Requirements coverage

| Business requirements | Design sections |
|---|---|
| REQ-001–REQ-011, REQ-026, REQ-029: navigation, entry, validation, management and the End heartburn shortcut | 4, 5 |
| REQ-027: one attack at a time | 5 |
| REQ-005, REQ-028: photos | 4, 5 |
| REQ-012–REQ-021, REQ-030–REQ-032: charts, day view and timeline interaction | 4, 7 |
| REQ-033, REQ-034: backup and restore | 4, 6 |
| REQ-022–REQ-025: persistence, privacy, time zones and errors | 5, 6, 7, 8 |
| REQ-035, REQ-036: language, formats and accessibility | 4 |

## 12. Implementation boundaries

The design excludes accounts, synchronization, automatic or scheduled backups, backup encryption, merging a backup into existing data, reminders, automatic food analysis and medical advice. It does not specify a website or server for downloading the APK. These can be considered separately if the business requirements change.

## 13. Implementation alignment

The working implementation keeps the boundaries above but consolidates closely related files:

- `EntryForm.kt` shares the consumption and heartburn form machinery. `AppViewModel.kt` handles screen actions and errors through the injected container instead of duplicating a view model per form. Compose saved state retains individual form fields across activity recreation.
- `Entry.kt` is the domain/backup representation; the two Room entities remain separate. Repository observations reread both tables inside a transaction, avoiding mixed snapshots during restore.
- `BackupService.kt` contains writer, staging reader and restore coordination; `BackupFormat.kt` owns the versioned format and validation. Restore preserves photo bytes rather than recompressing them.
- `DashboardData.kt` also contains the ongoing-attack selector. `TimelineData.kt` includes the pure layout/cluster calculations. The UI offers zoom buttons in addition to pinch gestures.
- The time-change flow, clock, time zone, entry repository and photo store can be replaced in tests. Camera integration is tested with the emulator's real CameraX pipeline, not claimed as physical-camera acceptance.
- Navigation labels reuse English string resources; remaining fixed English labels are colocated with their Compose screens. Additional languages are not in scope.
- Pending camera files are retained for up to seven days so a form restored after process death is not immediately stripped of its photo. Explicitly removing, retaking or discarding a pending photo schedules its deletion immediately.
- Backup archive and entry/photo size limits prevent generating or restoring files beyond the supported capacity; the limits and the owner-selected test-build installation path are documented in [Installation.md](./Installation.md).

The deliverable selected by the owner is a signed **test** APK. The production-ID owner-signed release and physical-phone acceptance remain deferred, not passed.
