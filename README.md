# AntiHB

A private, offline Android journal for food, drinks and heartburn. Record times, descriptions, sizes and optional camera photos; explore daily counts and a pinch-zoomable timeline; edit or delete entries; and back up everything to a file.

**Requires Android 12 or later. No account, server or internet connection is needed.**

## Install on your phone

The installable test APK is [app-debug.apk](./app/build/outputs/apk/debug/app-debug.apk). It appears on the phone as **AntiHB (test)**. This is a working application, not a navigation demo. The owner chose a test APK for now; a permanent owner-signed release is a separate step.

### Option A: Install over USB from your Mac

1. Connect the phone with a **data-capable** USB cable and unlock it.
2. On the phone, enable **Developer options** by tapping **Build number** seven times in Settings > About phone (the exact menus depend on the manufacturer).
3. Enable **USB debugging** in Developer options.
4. Open Terminal in this project folder and run:

   ```sh
   ADB="$HOME/Library/Android/sdk/platform-tools/adb"
   "$ADB" devices
   ```

5. Accept the USB debugging prompt on the phone **only if it is your own trusted computer**. Run the command again; the phone should be listed as `device`, not `unauthorized`.
6. Install the APK:

   ```sh
   "$ADB" -d install -r app/build/outputs/apk/debug/app-debug.apk
   ```

7. Open **AntiHB (test)** on the phone. You can turn USB debugging off again; the app does not need it to run.

`-d` targets a physical phone rather than a running emulator. If several phones are attached, replace `-d` with `-s YOUR_DEVICE_SERIAL`.

### Option B: Copy the APK and open it on the phone

1. Connect and unlock the phone, then choose **File transfer / Android Auto** for the USB connection.
2. Copy [app-debug.apk](./app/build/outputs/apk/debug/app-debug.apk) into the phone's **Download** folder.
   - Windows normally exposes the phone in File Explorer.
   - On a Mac, Finder does not browse Android MTP storage directly. Use an Android-compatible USB file-transfer utility, or use ADB after the setup in Option A:

     ```sh
     "$HOME/Library/Android/sdk/platform-tools/adb" -d push \
       app/build/outputs/apk/debug/app-debug.apk /sdcard/Download/AntiHB.apk
     ```

3. Open **Files** on the phone, open **Downloads**, and tap the APK.
4. If prompted, allow **Install unknown apps** for that Files application, then select **Install**. You can revoke that permission afterward.
5. Open **AntiHB (test)**.

Do not install the Android test-runner APK or the unsigned release APK. The file to install now is **app-debug.apk**.

## First use

- **Add data** > **Add food**, **Add drinks** or **Add heartburn**.
- Choose **Now** or **Select date and time**. Times use minute precision and the phone's current time zone; dates are `dd.MM.yyyy` and times are 24-hour.
- Food and drinks need a description. Size and camera photo are optional.
- Heartburn needs a severity from 1 to 10. Leave the end unset for an ongoing attack. **End heartburn** then appears on Home.
- **Dashboard** > **Heartburn cadence** or **Hybrid cadence**. Swipe the daily chart and tap any bar, including zero, to open a day.
- Drag the timeline to scroll; pinch or use its zoom buttons to zoom. Nearby entries open a chooser. Every entry is also in the chronological list below.
- Open an entry to edit or delete it. Editing a photo offers **Retake** and **Remove**.

The app records information for exploration, not medical diagnosis or proof that a particular food caused an attack.

## Keep a backup

1. Open **Backup and restore** > **Create backup**.
2. Choose **Downloads**, keep the suggested ZIP filename, and save it.
3. Check the success message, including any photos that could not be included.
4. Copy the file to your computer over USB. With ADB:

   ```sh
   "$HOME/Library/Android/sdk/platform-tools/adb" -d pull \
     /sdcard/Download/antihb-backup-YYYYMMDD-HHmm.zip "$HOME/Downloads/"
   ```

5. To restore, copy it back to the phone:

   ```sh
   "$HOME/Library/Android/sdk/platform-tools/adb" -d push \
     "$HOME/Downloads/antihb-backup-YYYYMMDD-HHmm.zip" /sdcard/Download/
   ```

6. In the app, select **Restore backup**, choose the ZIP and review the confirmation. **Restoring replaces all current entries and photos; it does not merge them.**

Replace the example filename with the actual one. The backup is **not encrypted** and contains personal records and photos. Keep it private. There is no automatic cloud backup. Uninstalling the app or losing the phone without a manual backup loses the data.

## Updates and build variants

- Back up before updating, and install with `adb install -r` or by opening the newer APK. **Do not uninstall first.**
- Test builds use `com.antihb.debug`; permanent releases use `com.antihb`. They are separate applications with separate data. To move from the test build to a release, create a backup in the test app and restore it in the release app.
- A test build is debuggable. Keep USB debugging disabled when not using it, and do not share the development signing key. Keep the same local debug key for future test updates; a differently signed APK cannot update an existing installation.
- An owner-signed permanent release and physical-phone acceptance are still pending. See [Installation.md](./documentation/Installation.md).

## Build and test

Use JDK 21, the Android SDK, SDK platform 35 and the included Gradle wrapper. Set `sdk.dir` in the ignored [local.properties](./local.properties) to your SDK path, or set `ANDROID_HOME`.

On this Mac:

```sh
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
export ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest :app:lintDebug
# With an emulator or an isolated test device connected:
./gradlew :app:connectedDebugAndroidTest
```

The build downloads development dependencies; the installed app itself works offline. Automated tests use synthetic data and the test application ID. Do not run instrumentation against a test installation containing records you want to keep.

## Verification and documentation

The app has been exercised on an Android 12 emulator, including camera capture, actual Android file-picker backup and restore, pinch zoom, validation, editing and deletion. This does **not** substitute for checking your physical phone's camera, installation, USB transfer or accessibility.

- [Business requirements](./documentation/BusinessRequirements.md)
- [Architecture](./documentation/ArchitectureDesign.md)
- [Implementation plan and progress](./documentation/ImplementationPlan.md)
- [Test cases and execution evidence](./documentation/TestCases.md)
- [Detailed installation, signing and recovery guide](./documentation/Installation.md)
