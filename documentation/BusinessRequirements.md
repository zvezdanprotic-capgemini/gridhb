# Business Requirements: Food, Drink and Heartburn Tracker

## Purpose and scope

Create a simple Android application for personal use on the owner's phone. It records food, drinks and heartburn attacks and displays them together so the owner can explore possible relationships. The application does not diagnose conditions or establish that a food or drink caused an attack.

The application is for one person, works offline and keeps its data on the phone. It needs no account and uses no cloud service. The owner can create a backup file on the phone, copy it to a computer over a USB connection, and restore it later. Without such a backup, data is lost if the phone is lost or replaced, or the app is uninstalled.

## User journeys and acceptance scenarios

### 1. Record food or drink

From the home screen, the user selects **Add data**, then **Add food** or **Add drinks**. The user enters the date and time, description, optional descriptive size and optional camera photo, and saves the entry.

- Given a valid description and time, when the user saves, the app returns to the home screen, confirms the save, and the entry is available after reopening the app.
- Given no size or photo, when the user saves, the entry is still accepted.
- Given the user chooses to take a photo but cancels, the entry can still be saved without one.
- Given a photo has been taken, the user can retake it or remove it before saving.

### 2. Record and complete a heartburn attack

From **Add data**, the user selects **Add heartburn**, enters the start, severity and optional description, and saves either an ongoing or completed attack. While an attack is ongoing, the home screen offers **End heartburn** to complete it quickly.

- Given a start and severity but no end, when the user saves, the attack remains ongoing.
- Given an end earlier than the start, when the user tries to save, the app explains the error and does not save the invalid change.
- Given an ongoing attack, when the user selects **End heartburn** on the home screen and saves, the attack becomes completed and the button disappears.
- Given an attack is ongoing, when the user tries to add another attack that starts later, the app explains that only one attack can exist at a time and does not save it.

### 3. Explore the dashboards

From the home screen, the user selects **Dashboard**, then either **Heartburn cadence** or **Hybrid cadence**. The chart opens on today; the user scrolls across daily counts and selects a day to inspect its timeline.

- Given multiple entries on a day, heartburn cadence shows the number of attacks started that day.
- Given multiple entries on a day, hybrid cadence shows separate heartburn, food and drink counts for that day.
- Given a day with no entries, the chart shows zero counts and the day can still be selected.
- Given an attack crossing midnight, it is counted on its start date and its overlapping interval is visible on each affected day's timeline.
- Given a future-dated entry, the chart extends far enough to reach it.
- Given a short attack or several entries close together, the user can zoom the timeline by pinching and can still select each entry.

### 4. Review and manage entries

From a day's view, the user selects an entry to see its details, edit it or delete it.

- Given an entry is edited and saved, its details, timeline and chart counts reflect the changes.
- Given a food or drink entry with a photo, the user can retake or remove the photo; the old photo is deleted from the phone.
- Given the user requests deletion, the app asks for confirmation; canceling retains the entry and confirming removes it.

### 5. Back up and restore

From the home screen, the user opens **Backup and restore**. The user creates a backup file, copies it to a computer over USB, and can later copy it back and restore it.

- Given saved entries and photos, when the user creates a backup and chooses where to save it, a single file containing all of them is written and the app confirms it.
- Given a valid backup file, when the user restores it and confirms the warning, the app's entries and photos are replaced by those in the backup.
- Given a damaged or unrelated file, when the user tries to restore it, the app explains the problem and the existing data is unchanged.

## Functional requirements

### Navigation and entry

- **REQ-001**: The home screen shall place an **Add data** button in its top half and provide a **Dashboard** button and access to **Backup and restore**.
- **REQ-002**: **Add data** shall offer **Add food**, **Add drinks** and **Add heartburn**.
- **REQ-003**: A food or drink entry shall contain a date and time, a description of at most 200 characters, an optional descriptive size of at most 100 characters and an optional photo.
- **REQ-004**: A food or drink entry shall require a date and time and a non-blank description. Size and photo shall not be required. Leading and trailing spaces in text shall be ignored.
- **REQ-005**: The user shall be able to take an optional food or drink photo using the phone's camera and associate it with the entry. Selecting an existing image is not included.
- **REQ-006**: A heartburn entry shall contain a start date and time, an optional end date and time, a severity and an optional description of at most 1,000 characters.
- **REQ-007**: A heartburn entry shall require a start date and time and an integer severity from 1 through 10, with no value preselected. An absent end indicates an ongoing attack.
- **REQ-008**: For food and drink times and heartburn start and end times, the user shall be able to choose **Now** or select a date and time. Future times are allowed. All times shall be recorded to the minute; **Now** is the current minute at the moment it is chosen.
- **REQ-009**: An end time shall be at or after the attack's start; an end in the same minute as the start is valid. The app shall explain validation errors and prevent invalid entries or edits from being saved.
- **REQ-010**: The user shall be able to view, edit and save each entry, including adding an end to an ongoing attack or clearing it again.
- **REQ-011**: The user shall be able to delete an entry after confirmation. Canceling the confirmation shall leave it unchanged.
- **REQ-026**: When an attack has started and has no end, the home screen shall show an **End heartburn** button. Selecting it shall open that attack for editing with the end preset to the current time, so the user can adjust and save it. The button shall not be shown otherwise.
- **REQ-027**: Only one heartburn attack can exist at a time. The app shall not save an attack that overlaps another attack or has the same start time, and shall explain why. An ongoing attack counts as lasting indefinitely, so no attack with a later start can be saved until it is ended. An attack may start in the same minute in which the previous attack ended.
- **REQ-028**: Before saving and when editing a food or drink entry, the user shall be able to retake its photo or remove it. Photos that are removed or replaced, and photos of deleted entries, shall be deleted from the phone. Photos shall be stored at a reduced size, with the longest side at most 1,600 pixels.
- **REQ-029**: After saving a new entry the app shall return to the home screen and confirm the save. After an edit it shall return to the entry's details, and after a deletion to the day view. Leaving a form that has unsaved input shall require confirmation.

### Dashboards and daily view

- **REQ-012**: The dashboard shall offer **Heartburn cadence** and **Hybrid cadence**.
- **REQ-013**: Heartburn cadence shall display a horizontally scrollable daily chart with one standing bar per day and the number of attacks started that day shown in the bar.
- **REQ-014**: Hybrid cadence shall display a horizontally scrollable daily chart with three standing bars per day: heartburn attacks started, food entries and drink entries. Each bar shall show its count and identify its category.
- **REQ-015**: Both charts shall include every calendar day from the earliest recorded event date through today, including days with zero counts. If an event date is in the future, the charts shall extend through the latest recorded event date. If all events are in the future, the charts shall start today.
- **REQ-016**: Selecting any day's bar, including a zero-count bar, shall open that day's view. In hybrid cadence, any of the three bars shall open the same view.
- **REQ-017**: The day view shall show a horizontally scrollable timeline covering the selected calendar day from midnight to midnight, with food and drink events at their recorded times and heartburn attacks as start-to-end intervals.
- **REQ-018**: An attack shall be counted once, on its start date. If it crosses midnight, each affected day's timeline shall show the portion overlapping that day.
- **REQ-019**: An ongoing attack shall be shown from its start through the current time, limited to the displayed day. A future-starting ongoing attack shall not display an interval before its start.
- **REQ-020**: Selecting an entry on the timeline or in the day's entry list shall show its recorded details, including the photo if present, and provide access to edit and delete actions.
- **REQ-021**: When no entries exist, the dashboard shall communicate that there is no data and provide a way to return to add data.
- **REQ-030**: Each chart shall open with today in view. Days shall run from the oldest on the left to the newest on the right.
- **REQ-031**: The timeline shall open showing about six hours and support pinch zoom between the whole day and about 30 minutes per screen width. Every entry shall remain selectable whatever its duration or the zoom level; when entries are too close together to select separately, selecting them shall offer a list to choose from. The day view shall also list the day's entries in time order below the timeline.
- **REQ-032**: The day view shall show its date and provide previous-day and next-day controls within the charts' date range.

### Backup and restore

- **REQ-033**: From **Backup and restore**, the user shall be able to create a backup: a single file containing all entries and photos, saved to a location on the phone that the user chooses, so that it can be copied to a computer over USB. The app shall confirm success with the file name and report how many photos could not be included, if any.
- **REQ-034**: The user shall be able to restore from a backup file chosen on the phone. After a confirmation warning that the current entries and photos will be replaced, the app shall replace them with the backup's contents. A file that is damaged, is not a backup of this app, or comes from an unsupported newer version shall be rejected with an explanation, leaving the existing data unchanged.

### Data, privacy and presentation

- **REQ-022**: Entries and associated photos shall persist on the phone across app restarts and shall be available without an internet connection.
- **REQ-023**: The app shall not require an account or transmit recorded data over a network. Recorded data shall leave the app only in a backup file that the user explicitly creates. Automatic, scheduled and cloud backups are out of scope, and Android's own cloud backup and phone-to-phone transfer shall not include the app's data.
- **REQ-024**: Dates and times shall be displayed and grouped into calendar days using the phone's current local time zone. If a selected local time does not exist because clocks moved forward, the app shall move it forward by the skipped hour (for example 02:30 becomes 03:30) and show the adjusted value. If a selected local time occurs twice because clocks moved back, the app shall use its first occurrence. On such days the timeline spans 23 or 25 hours.
- **REQ-025**: If a photo cannot be captured, or an entry, backup or restore cannot be completed, the app shall inform the user rather than report success.
- **REQ-035**: The app's text shall be in English. Dates shall be shown in day-month-year order (for example 03.12.2026) and times in 24-hour form (for example 14:05), with weeks starting on Monday, regardless of the phone's regional settings.
- **REQ-036**: Food, drink and heartburn shall be distinguishable by labels, not by color alone. Screens shall remain usable with the phone's larger text setting, and interactive elements shall have descriptive labels for the screen reader.

## Key entities

- **Food entry**: Date and time, description, optional size and optional photo.
- **Drink entry**: Date and time, description, optional size and optional photo.
- **Heartburn attack**: Start, optional end, severity and optional description. An attack without an end is ongoing. Attacks never overlap.
- **Calendar day**: A local calendar date used to group counts and present a timeline.
- **Backup file**: A single file holding all entries and photos at the moment it was created.

## Assumptions and boundaries

- The application has a single personal user and no selling or distribution features are required.
- Each food or drink entry has at most one photo. Photos are optional and come from the camera only.
- Size is free text, not a standardized measurement. Food and drink descriptions need not come from a predefined list.
- Attack duration is typically a few minutes, but no maximum duration is enforced.
- For chart range purposes, recorded event dates include food and drink times and heartburn start and end times. This makes an attack's end day accessible even when it crosses midnight.
- The app displays recorded information for exploration; automated correlation, alerts, recommendations and medical advice are out of scope.
- Times are interpreted in the phone's current local time zone; changing that time zone can change which calendar day an event appears under.
- A backup file is not encrypted: anyone who obtains it can read the entries and photos. Keeping it safe is the owner's responsibility.
- Restoring replaces all current data; merging a backup with existing entries is out of scope.
- Copying the backup file between the phone and a computer is done by the owner with the computer's own tools, not by the app.

## Success criteria

- A user can save and later reopen one food entry, one drink entry and one heartburn entry, including an ongoing attack, and end that attack from the home screen.
- For a test dataset containing zero-entry days, multiple entries, a future entry and an overnight attack, both charts display the specified daily counts and allow navigation to each day.
- The day view displays every test event at its recorded time and every attack's applicable interval, with every entry selectable and access to full details.
- Valid edits persist after restarting the app, and confirmed deletions disappear from both details and charts.
- A backup created on the phone, copied to a computer and back, restores every entry and photo into an empty installation.
- All core journeys work with the phone offline and without an account.
